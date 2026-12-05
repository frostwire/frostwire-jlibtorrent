package com.frostwire.jlibtorrent;

import com.frostwire.jlibtorrent.alerts.AlertType;
import com.frostwire.jlibtorrent.swig.settings_pack;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.math.BigInteger;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * The typed, Java-like additions that replace the raw {@code swig()} calls applications used to need:
 * settings, IP filter, priorities, alert type ids, info-hashes, I2P peer addresses, tracker scrape values
 * and torrent metadata helpers.
 *
 * @author gubatron
 */
public class JavaFriendlyApiTest {

    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    // ---- SettingsPack ----

    @Test
    public void i2pSettingsRoundTripAndMatchTheNativeKeys() {
        SettingsPack sp = new SettingsPack();
        assertFalse(sp.hasI2pHostname());
        assertFalse(sp.hasI2pPort());
        assertFalse(sp.hasAllowI2pMixed());

        sp.i2pHostname("127.0.0.1").i2pPort(7656).allowI2pMixed(true)
                .i2pInboundQuantity(3).i2pOutboundQuantity(4)
                .i2pInboundLength(2).i2pOutboundLength(1)
                .i2pInboundLengthVariance(1).i2pOutboundLengthVariance(-1);

        assertEquals("127.0.0.1", sp.i2pHostname());
        assertEquals(7656, sp.i2pPort());
        assertTrue(sp.allowI2pMixed());
        assertEquals(3, sp.i2pInboundQuantity());
        assertEquals(4, sp.i2pOutboundQuantity());
        assertEquals(2, sp.i2pInboundLength());
        assertEquals(1, sp.i2pOutboundLength());
        assertEquals(1, sp.i2pInboundLengthVariance());
        assertEquals(-1, sp.i2pOutboundLengthVariance());
        assertTrue(sp.hasI2pHostname());
        assertTrue(sp.hasI2pPort());
        assertTrue(sp.hasAllowI2pMixed());

        // the same values through the raw keys applications used before
        assertEquals("127.0.0.1", sp.getString(settings_pack.string_types.i2p_hostname.swigValue()));
        assertEquals(7656, sp.getInteger(settings_pack.int_types.i2p_port.swigValue()));
        assertTrue(sp.getBoolean(settings_pack.bool_types.allow_i2p_mixed.swigValue()));
        assertEquals(3, sp.getInteger(settings_pack.int_types.i2p_inbound_quantity.swigValue()));
        assertEquals(4, sp.getInteger(settings_pack.int_types.i2p_outbound_quantity.swigValue()));
    }

    @Test
    public void proxySettingsRoundTrip() {
        SettingsPack sp = new SettingsPack();
        assertEquals(ProxyType.NONE, sp.proxyType());
        sp.proxyType(ProxyType.SOCKS5_PW).proxyHostname("proxy.example.org").proxyPort(1080)
                .proxyUsername("user").proxyPassword("secret")
                .proxyHostnames(true).proxyPeerConnections(true).proxyTrackerConnections(false);
        assertEquals(ProxyType.SOCKS5_PW, sp.proxyType());
        assertEquals("proxy.example.org", sp.proxyHostname());
        assertEquals(1080, sp.proxyPort());
        assertEquals("user", sp.proxyUsername());
        assertEquals("secret", sp.proxyPassword());
        assertTrue(sp.proxyHostnames());
        assertTrue(sp.proxyPeerConnections());
        assertFalse(sp.proxyTrackerConnections());
        assertEquals(settings_pack.proxy_type_t.socks5_pw.swigValue(),
                sp.getInteger(settings_pack.int_types.proxy_type.swigValue()));
    }

    @Test
    public void everyProxyTypeMapsToItsNativeValueAndBack() {
        for (ProxyType t : ProxyType.values()) {
            assertEquals(t, ProxyType.fromValue(t.value()));
        }
        assertEquals(settings_pack.proxy_type_t.none.swigValue(), ProxyType.NONE.value());
        assertEquals(settings_pack.proxy_type_t.socks4.swigValue(), ProxyType.SOCKS4.value());
        assertEquals(settings_pack.proxy_type_t.socks5.swigValue(), ProxyType.SOCKS5.value());
        assertEquals(settings_pack.proxy_type_t.http.swigValue(), ProxyType.HTTP.value());
        assertEquals(settings_pack.proxy_type_t.http_pw.swigValue(), ProxyType.HTTP_PW.value());
        assertTrue(ProxyType.SOCKS5_PW.needsAuthentication());
        assertTrue(ProxyType.HTTP_PW.needsAuthentication());
        assertFalse(ProxyType.SOCKS5.needsAuthentication());
        assertFalse(ProxyType.NONE.needsAuthentication());
        try {
            ProxyType.fromValue(99);
            fail("99 is not a proxy type");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("99"));
        }
    }

    @Test
    public void miscSessionSettingsRoundTrip() {
        SettingsPack sp = new SettingsPack();
        sp.maxRetryPortBind(5).enableIpNotifier(false).userAgent("FrostWire/test");
        assertEquals(5, sp.maxRetryPortBind());
        assertFalse(sp.enableIpNotifier());
        assertEquals("FrostWire/test", sp.userAgent());
        sp.enableIpNotifier(true);
        assertTrue(sp.enableIpNotifier());
    }

    @Test
    public void theFingerprintCanBeSetFromText() {
        SettingsPack sp = new SettingsPack();
        sp.setPeerFingerprint("-FW2130-");
        assertEquals("-FW2130-", new String(sp.getPeerFingerprint(), java.nio.charset.StandardCharsets.ISO_8859_1));
    }

    @Test
    public void theListenPortIsKnownWhileRunning() {
        assertEquals(-1, new SessionManager().listenPort());
        try (LoopbackSession s = LoopbackSession.start()) {
            assertEquals(s.listenPort(), s.sm.listenPort());
            assertTrue(s.sm.listenPort() > 0);
        }
    }

    @Test
    public void thePeerFingerprintHelperIsPublic() {
        String fw = SessionManager.peerFingerprint("FW");
        assertTrue(fw, fw.matches("-FW\\d{4}-"));
    }

    // ---- IpFilter ----

    @Test
    public void ipFilterBlocksRangesOfBothVersions() {
        try (IpFilter f = new IpFilter()) {
            assertTrue(f.isEmpty());
            f.block("10.0.0.0", "10.255.255.255");
            f.block("2001:db8::", "2001:db8:ffff:ffff:ffff:ffff:ffff:ffff");
            assertFalse(f.isEmpty());
            assertTrue(f.isBlocked("10.1.2.3"));
            assertTrue(f.isBlocked(new Address("10.255.255.255")));
            assertFalse(f.isBlocked("11.0.0.0"));
            assertTrue(f.isBlocked("2001:db8::1"));
            assertFalse(f.isBlocked("2001:db9::1"));

            // an exception inside a blocked range
            f.addRule("10.0.0.10", "10.0.0.20", false);
            assertFalse(f.isBlocked("10.0.0.15"));
            assertTrue(f.isBlocked("10.0.0.21"));
            assertNotNull(f.swig());
        }
    }

    @Test
    public void ipFilterRejectsBadRanges() {
        IpFilter f = new IpFilter();
        try {
            f.block("not an ip", "10.0.0.1");
            fail("bad address");
        } catch (IllegalArgumentException expected) {
            // fine
        }
        try {
            f.block("10.0.0.1", "::1");
            fail("mixed versions");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("different IP versions"));
        }
        assertTrue(f.isEmpty());
        f.close();
    }

    @Test
    public void theSessionKeepsItsOwnCopyOfTheFilter() {
        try (LoopbackSession s = LoopbackSession.start()) {
            try (IpFilter empty = s.sm.ipFilter()) {
                assertTrue(empty.isEmpty());
            }
            IpFilter f = new IpFilter();
            f.block("203.0.113.0", "203.0.113.255");
            s.sm.ipFilter(f);
            f.block("198.51.100.0", "198.51.100.255"); // not applied to the session
            try (IpFilter fromSession = s.sm.ipFilter()) {
                assertTrue(fromSession.isBlocked("203.0.113.9"));
                assertFalse(fromSession.isBlocked("198.51.100.9"));
            }
            s.sm.ipFilter(new IpFilter());
            try (IpFilter cleared = s.sm.ipFilter()) {
                assertTrue(cleared.isEmpty());
            }
            f.close();
        }
    }

    @Test
    public void aStoppedSessionHasAnEmptyFilterAndIgnoresNewOnes() {
        SessionManager sm = new SessionManager();
        assertFalse(sm.isRunning());
        IpFilter f = sm.ipFilter();
        assertTrue(f.isEmpty());
        f.block("1.2.3.4", "1.2.3.5");
        sm.ipFilter(f);
        assertTrue(sm.ipFilter().isEmpty());
        assertNull(sm.saveStateEntry());
    }

    @Test
    public void sessionHandleExposesTheFilterToo() {
        try (LoopbackSession s = LoopbackSession.start()) {
            SessionHandle h = new SessionHandle(s.sm.swig());
            IpFilter f = new IpFilter();
            f.block("192.0.2.0", "192.0.2.255");
            h.ipFilter(f);
            assertTrue(h.ipFilter().isBlocked("192.0.2.77"));
            assertTrue(s.sm.ipFilter().isBlocked("192.0.2.77"));
        }
    }

    @Test
    public void addressValidation() {
        assertTrue(Address.isValid("127.0.0.1"));
        assertTrue(Address.isValid("::1"));
        assertFalse(Address.isValid("localhost"));
        assertFalse(Address.isValid(""));
        assertFalse(Address.isValid(null));
    }

    // ---- small value helpers ----

    @Test
    public void alertTypeCodes() {
        assertArrayEquals(new int[0], AlertType.codes());
        assertArrayEquals(new int[]{AlertType.ADD_TORRENT.swig(), AlertType.TORRENT_FINISHED.swig()},
                AlertType.codes(AlertType.ADD_TORRENT, AlertType.TORRENT_FINISHED));
    }

    @Test
    public void priorityValues() {
        for (Priority p : Priority.values()) {
            assertEquals(p.swig(), p.value());
            assertEquals(p, Priority.fromValue(p.value()));
        }
        assertEquals(0, Priority.IGNORE.value());
        assertEquals(7, Priority.SEVEN.value());
        try {
            Priority.fromValue(8);
            fail("8 is not a priority");
        } catch (IllegalArgumentException expected) {
            // fine
        }
    }

    @Test
    public void infoHashConstructors() {
        Sha1Hash v1 = new Sha1Hash(TestTorrents.bytes(20, 1));
        Sha256Hash v2 = new Sha256Hash(TestTorrents.bytes(32, 2));
        InfoHash only1 = new InfoHash(v1);
        assertTrue(only1.hasV1());
        assertFalse(only1.hasV2());
        assertEquals(v1, only1.getV1());
        InfoHash only2 = new InfoHash(v2);
        assertFalse(only2.hasV1());
        assertTrue(only2.hasV2());
        assertEquals(v2, only2.getV2());
        InfoHash hybrid = new InfoHash(v1, v2);
        assertTrue(hybrid.hasV1());
        assertTrue(hybrid.hasV2());
        assertEquals(v1, hybrid.getV1());
        assertEquals(v2, hybrid.getV2());
    }

    @Test
    public void torrentBuilderCanOmitFileAttributes() throws Exception {
        File root = TestTorrents.content(folder.newFolder("na"), "na", "a.bin", 20000);
        assertNotNull(TorrentBuilder.NO_ATTRIBUTES);
        TorrentInfo ti = TestTorrents.torrentInfo(TestTorrents.builder(root)
                .flags(TorrentBuilder.V1_ONLY.or_(TorrentBuilder.NO_ATTRIBUTES)));
        assertEquals(1, ti.numFiles());
    }

    // ---- I2P addresses of peers ----

    private static String referenceBase32(byte[] hash) {
        // RFC 4648 base32, lower case, no padding, computed with BigInteger
        String alphabet = "abcdefghijklmnopqrstuvwxyz234567";
        BigInteger n = new BigInteger(1, hash).shiftLeft(4); // 256 bits -> 260 bits = 52 characters
        StringBuilder sb = new StringBuilder();
        for (int i = 51; i >= 0; i--) {
            sb.append(alphabet.charAt(n.shiftRight(i * 5).intValue() & 31));
        }
        return sb.toString() + ".b32.i2p";
    }

    @Test
    public void anI2pPeerHasABase32Address() {
        for (long seed = 0; seed < 5; seed++) {
            byte[] hash = TestTorrents.bytes(32, seed);
            PeerInfo p = new PeerInfo(new com.frostwire.jlibtorrent.swig.peer_info());
            assertFalse(p.isI2p());
            assertNull(p.i2pDestination());
            assertNull(p.i2pAddress());
            p.i2pDestination = new Sha256Hash(hash);
            assertEquals(referenceBase32(hash), p.i2pAddress());
            assertEquals(p.i2pDestination, new Sha256Hash(hash));
        }
        byte[] zeros = new byte[32];
        PeerInfo z = new PeerInfo(new com.frostwire.jlibtorrent.swig.peer_info());
        z.i2pDestination = new Sha256Hash(zeros);
        assertEquals("a".repeat(52) + ".b32.i2p", z.i2pAddress());
    }

    // ---- trackers, metadata ----

    @Test
    public void aTrackerThatNeverAnsweredHasNoScrapeAndIsNotWorking() {
        AnnounceEntry e = new AnnounceEntry("http://127.0.0.1:1/announce");
        assertEquals(0, e.scrapeComplete());
        assertEquals(0, e.scrapeIncomplete());
        assertEquals(0L, e.scrapeDownloaded());
        assertFalse(e.isWorking());
    }

    @Test
    public void torrentInfoHelpers() throws Exception {
        File save = folder.newFolder("ti");
        File root = new File(save, "folder");
        assertTrue(new File(root, "sub").mkdirs());
        java.nio.file.Files.write(new File(root, "a.bin").toPath(), TestTorrents.bytes(40000, 42));
        java.nio.file.Files.write(new File(root, "sub/b.bin").toPath(), TestTorrents.bytes(5000, 43));
        TorrentInfo ti = new TorrentInfo(new TorrentBuilder().path(root).pieceSize(16384)
                .flags(TorrentBuilder.V2_ONLY).generate().entry().bencode());
        assertTrue(ti.infoHashes().hasV2());
        assertFalse(ti.infoHashes().hasV1());
        assertEquals(ti.infoHashV2(), ti.infoHashes().getV2());

        try (LoopbackSession s = LoopbackSession.start()) {
            s.sm.download(ti, save);
            TorrentHandle th = null;
            for (int i = 0; i < 300 && (th == null || !th.status(true).isSeeding()); i++) {
                Thread.sleep(100);
                th = s.sm.find(ti);
            }
            assertNotNull(th);
            assertTrue("state " + th.status(true).state() + " err " + th.status(true).errorCode().message() + " prog " + th.status(true).progress(), th.status(true).isSeeding());
            assertEquals(ti.infoHashV2(), th.infoHashes().getV2());

            // the session's metadata has no v2 piece layers: toEntry() refuses it ...
            TorrentInfo fromSession = th.torrentFile();
            try {
                fromSession.toEntry();
                fail("a v2 torrent without piece layers can't be written");
            } catch (IllegalStateException expected) {
                assertTrue(expected.getMessage().startsWith("Can't write this torrent"));
            }
            // ... unless the missing layers are allowed, which is enough to read the info dictionary
            Entry e = fromSession.toEntry(true);
            assertNotNull(e.dictionary().get("info"));
            assertEquals(ti.name(), Entry.bdecode(e.bencode()).dictionary().get("info").dictionary().get("name").string());
            // with the layers it is the same as before
            assertTrue(ti.toEntry(false).bencode().length > 0);
            assertArrayEquals(ti.toEntry().bencode(), ti.toEntry(false).bencode());
            fromSession.close(); // only drops this reference
            assertNotNull(th.torrentFile());
        }
        ti.close();
    }

    @Test
    public void aTorrentInfoCanBeClosed() throws Exception {
        File root = TestTorrents.content(folder.newFolder("close"), "close", "c.bin", 20000);
        TorrentInfo ti = TestTorrents.torrentInfo(TestTorrents.builder(root).flags(TorrentBuilder.V1_ONLY));
        try (TorrentInfo copy = TorrentInfo.bdecode(ti.bencode())) {
            assertEquals(ti.name(), copy.name());
            copy.swigParams(); // creates the add_torrent_params, which close() frees too
        }
    }

    @Test
    public void theSessionStateIsAnEntryTheApplicationCanExtend() {
        try (LoopbackSession s = LoopbackSession.start()) {
            Entry state = s.sm.saveStateEntry();
            assertNotNull(state);
            state.dictionary().put("app-version", new Entry(42));
            Entry back = Entry.bdecode(state.bencode());
            assertEquals(42, back.dictionary().get("app-version").integer());
            // what saveState() holds is the same data, loadable as session params
            assertNotNull(new SessionParams(s.sm.saveState()));
        }
    }
}
