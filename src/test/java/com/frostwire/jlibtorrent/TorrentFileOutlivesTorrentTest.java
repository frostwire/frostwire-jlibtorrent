package com.frostwire.jlibtorrent;

import com.frostwire.jlibtorrent.swig.torrent_handle;
import com.frostwire.jlibtorrent.swig.torrent_info;
import com.frostwire.jlibtorrent.swig.torrent_info_ref;
import org.junit.Assume;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * {@link TorrentHandle#torrentFile()} used to wrap a raw pointer into the session's metadata,
 * which libtorrent frees when the torrent is removed or the session stops: reading the
 * {@link TorrentInfo} afterwards crashed the JVM with SIGSEGV (frostwire/frostwire#1531). It now
 * holds a native {@code torrent_info_ref} (shared_ptr) so the metadata stays valid until the
 * {@link TorrentInfo} is closed or garbage collected.
 */
public class TorrentFileOutlivesTorrentTest {

    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    private static SessionManager startSessionOrSkip() {
        SessionManager sm = new SessionManager(false);
        try {
            sm.start();
        } catch (Throwable noNativeLibrary) {
            Assume.assumeNoException("needs the native library", noNativeLibrary);
        }
        return sm;
    }

    private static TorrentHandle waitForTorrent(SessionManager sm, TorrentInfo added) throws InterruptedException {
        TorrentHandle th = null;
        long deadline = System.currentTimeMillis() + 10000;
        while (th == null && System.currentTimeMillis() < deadline) {
            th = sm.find(added);
            if (th == null) {
                Thread.sleep(50);
            }
        }
        assertNotNull("the torrent was added", th);
        return th;
    }

    private static void waitForRemoval(SessionManager sm, TorrentInfo added) throws InterruptedException {
        long deadline = System.currentTimeMillis() + 10000;
        while (sm.find(added) != null && System.currentTimeMillis() < deadline) {
            Thread.sleep(50);
        }
        assertNull("the torrent was removed", sm.find(added));
    }

    private static void churnMemory() throws InterruptedException {
        Thread.sleep(500);
        for (int i = 0; i < 50; i++) {
            byte[] garbage = new byte[1 << 20];
            garbage[0] = (byte) i;
            System.gc();
        }
    }

    @Test
    public void theMetadataStaysReadableAfterTheTorrentIsRemoved() throws Exception {
        SessionManager sm = startSessionOrSkip();
        try {
            byte[] torrentBytes = Utils.resourceBytes("test4.torrent");
            TorrentInfo added = TorrentInfo.bdecode(torrentBytes);
            File saveDir = folder.newFolder("jlt-1531-remove");
            sm.download(added, saveDir);

            TorrentHandle th = waitForTorrent(sm, added);
            TorrentInfo held = th.torrentFile();
            assertNotNull(held);
            String name = held.name();
            int files = held.numFiles();
            long total = held.totalSize();

            sm.remove(th);
            waitForRemoval(sm, added);
            churnMemory();

            // before the fix this read freed memory
            assertEquals(name, held.name());
            assertEquals(files, held.numFiles());
            assertEquals(total, held.totalSize());
            assertTrue(held.numFiles() > 0);

            held.close();
            // close() must be idempotent and invalidate further native reads
            held.close();
            try {
                held.name();
                fail("reading a closed TorrentInfo must throw IllegalStateException");
            } catch (IllegalStateException expected) {
                // expected
            }
        } finally {
            sm.stop();
        }
    }

    @Test
    public void theMetadataStaysReadableAfterTheSessionStops() throws Exception {
        SessionManager sm = startSessionOrSkip();
        TorrentInfo held;
        String name;
        int files;
        long total;
        try {
            byte[] torrentBytes = Utils.resourceBytes("test4.torrent");
            TorrentInfo added = TorrentInfo.bdecode(torrentBytes);
            File saveDir = folder.newFolder("jlt-1531-stop");
            sm.download(added, saveDir);

            TorrentHandle th = waitForTorrent(sm, added);
            held = th.torrentFile();
            assertNotNull(held);
            name = held.name();
            files = held.numFiles();
            total = held.totalSize();
        } finally {
            sm.stop();
        }

        churnMemory();

        assertEquals(name, held.name());
        assertEquals(files, held.numFiles());
        assertEquals(total, held.totalSize());
        held.close();
    }

    @Test
    public void closingTorrentFileDropsOnlyThisReferenceWhileTorrentStaysLive() throws Exception {
        SessionManager sm = startSessionOrSkip();
        try {
            byte[] torrentBytes = Utils.resourceBytes("test4.torrent");
            TorrentInfo added = TorrentInfo.bdecode(torrentBytes);
            File saveDir = folder.newFolder("jlt-1531-close");
            sm.download(added, saveDir);

            TorrentHandle th = waitForTorrent(sm, added);
            String expectedName;
            try (TorrentInfo first = th.torrentFile()) {
                assertNotNull(first);
                expectedName = first.name();
            }

            try (TorrentInfo second = th.torrentFile()) {
                assertNotNull(second);
                assertEquals(expectedName, second.name());
            }
        } finally {
            sm.stop();
        }
    }

    @Test
    public void torrentStatusRefOutlivesTorrentRemoval() throws Exception {
        SessionManager sm = startSessionOrSkip();
        try {
            byte[] torrentBytes = Utils.resourceBytes("test4.torrent");
            TorrentInfo added = TorrentInfo.bdecode(torrentBytes);
            File saveDir = folder.newFolder("jlt-1531-status");
            sm.download(added, saveDir);

            TorrentHandle th = waitForTorrent(sm, added);
            TorrentStatus status = th.status(TorrentHandle.QUERY_TORRENT_FILE);
            torrent_info_ref ref = status.swig().torrent_file_ref();
            assertNotNull(ref);
            try {
                torrent_info ti = ref.get();
                assertNotNull(ti);
                String name = ti.name();

                sm.remove(th);
                waitForRemoval(sm, added);
                churnMemory();

                assertTrue(ti.is_valid());
                assertEquals(name, ti.name());
            } finally {
                ref.delete();
            }
        } finally {
            sm.stop();
        }
    }

    @Test
    public void subclassOverridingTorrentFilePtrStillWorks() throws Exception {
        byte[] torrentBytes = Utils.resourceBytes("test4.torrent");
        TorrentInfo metadata = TorrentInfo.bdecode(torrentBytes);
        try {
            torrent_handle fakeSwig = new torrent_handle(0, false) {
                @Override
                public boolean is_valid() {
                    return true;
                }

                @Override
                public torrent_info torrent_file_ptr() {
                    return metadata.swig();
                }
            };
            TorrentInfo fromFake = new TorrentHandle(fakeSwig).torrentFile();
            assertNotNull(fromFake);
            assertEquals(metadata.name(), fromFake.name());
            assertEquals(metadata.numFiles(), fromFake.numFiles());
        } finally {
            metadata.close();
        }
    }
}
