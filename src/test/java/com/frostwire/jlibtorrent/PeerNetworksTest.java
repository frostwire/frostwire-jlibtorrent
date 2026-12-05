package com.frostwire.jlibtorrent;

import com.frostwire.jlibtorrent.alerts.SaveResumeDataAlert;
import com.frostwire.jlibtorrent.alerts.TorrentFinishedAlert;
import com.frostwire.jlibtorrent.swig.torrent_flags_t;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.util.concurrent.CompletableFuture;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * The per-torrent peer network flags of libtorrent 2.1.4 (arvidn/libtorrent#9259):
 * {@code allow_i2p_peers} and {@code allow_clearnet_peers}, through {@link TorrentFlags},
 * {@link PeerNetworks}, {@link AddTorrentParams} and {@link TorrentHandle}, resume data included,
 * and their effect on which peers a torrent accepts.
 *
 * @author gubatron
 */
public class PeerNetworksTest {

    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    @Test
    public void flagBitsMatchLibtorrent() {
        // include/libtorrent/torrent_flags.hpp: allow_i2p_peers = 26_bit, allow_clearnet_peers = 27_bit
        assertEquals(1 << 26, TorrentFlags.ALLOW_I2P_PEERS.to_int());
        assertEquals(1 << 27, TorrentFlags.ALLOW_CLEARNET_PEERS.to_int());
        // i2p_torrent = 24_bit, disable_v1_hashes = 25_bit
        assertEquals(1 << 24, TorrentFlags.I2P_TORRENT.to_int());
        assertEquals(1 << 25, TorrentFlags.DISABLE_V1_HASHES.to_int());
        assertTrue(TorrentFlags.has(TorrentFlags.ALL, TorrentFlags.ALLOW_I2P_PEERS));
        assertTrue(TorrentFlags.has(TorrentFlags.ALL, TorrentFlags.ALLOW_CLEARNET_PEERS));
        assertFalse(TorrentFlags.has(TorrentFlags.PAUSED, TorrentFlags.ALLOW_I2P_PEERS));
    }

    @Test
    public void hasNeedsEveryBit() {
        torrent_flags_t both = TorrentFlags.PAUSED.or_(TorrentFlags.AUTO_MANAGED);
        assertTrue(TorrentFlags.has(both, TorrentFlags.PAUSED));
        assertTrue(TorrentFlags.has(both, both));
        assertFalse(TorrentFlags.has(TorrentFlags.PAUSED, both));
    }

    @Test
    public void enumMapsToFlagsAndBack() {
        assertEquals(0, PeerNetworks.AUTO.flags().to_int());
        assertEquals(TorrentFlags.ALLOW_I2P_PEERS.to_int(), PeerNetworks.I2P_ONLY.flags().to_int());
        assertEquals(TorrentFlags.ALLOW_CLEARNET_PEERS.to_int(), PeerNetworks.CLEARNET_ONLY.flags().to_int());
        assertEquals(TorrentFlags.ALLOW_I2P_PEERS.or_(TorrentFlags.ALLOW_CLEARNET_PEERS).to_int(),
                PeerNetworks.MIXED.flags().to_int());
        for (PeerNetworks n : PeerNetworks.values()) {
            assertEquals(n, PeerNetworks.fromFlags(n.flags()));
            assertEquals(n, PeerNetworks.of(n.allowsI2p(), n.allowsClearnet()));
        }
        assertFalse(PeerNetworks.AUTO.allowsI2p());
        assertFalse(PeerNetworks.AUTO.allowsClearnet());
        assertTrue(PeerNetworks.I2P_ONLY.allowsI2p());
        assertFalse(PeerNetworks.I2P_ONLY.allowsClearnet());
        assertFalse(PeerNetworks.CLEARNET_ONLY.allowsI2p());
        assertTrue(PeerNetworks.CLEARNET_ONLY.allowsClearnet());
        assertTrue(PeerNetworks.MIXED.allowsI2p());
        assertTrue(PeerNetworks.MIXED.allowsClearnet());
    }

    @Test
    public void applyToKeepsTheOtherBitsAndReplacesTheNetworks() {
        torrent_flags_t base = TorrentFlags.PAUSED.or_(TorrentFlags.ALLOW_I2P_PEERS);
        torrent_flags_t r = PeerNetworks.CLEARNET_ONLY.applyTo(base);
        assertEquals(PeerNetworks.CLEARNET_ONLY, PeerNetworks.fromFlags(r));
        assertTrue(TorrentFlags.has(r, TorrentFlags.PAUSED));
        assertFalse(TorrentFlags.has(r, TorrentFlags.ALLOW_I2P_PEERS));
        assertEquals(PeerNetworks.AUTO, PeerNetworks.fromFlags(PeerNetworks.AUTO.applyTo(base)));
    }

    @Test
    public void addTorrentParamsRoundTripsTheChoice() {
        AddTorrentParams p = new AddTorrentParams();
        torrent_flags_t before = p.flags();
        assertEquals(PeerNetworks.AUTO, p.peerNetworks());
        for (PeerNetworks n : PeerNetworks.values()) {
            p.peerNetworks(n);
            assertEquals(n, p.peerNetworks());
            assertEquals(n.allowsI2p(), TorrentFlags.has(p.flags(), TorrentFlags.ALLOW_I2P_PEERS));
            assertEquals(n.allowsClearnet(), TorrentFlags.has(p.flags(), TorrentFlags.ALLOW_CLEARNET_PEERS));
        }
        p.peerNetworks(PeerNetworks.AUTO);
        assertEquals(before.to_int(), p.flags().to_int());
    }

    @Test
    public void theChoiceSurvivesWriteAndReadResumeData() {
        for (PeerNetworks n : PeerNetworks.values()) {
            AddTorrentParams p = AddTorrentParams.createInstance();
            p.peerNetworks(n);
            Entry resume = AddTorrentParams.writeResumeData(p);
            assertEquals(n.allowsI2p(), resume.dictionary().get("allow_i2p_peers").integer() == 1);
            assertEquals(n.allowsClearnet(), resume.dictionary().get("allow_clearnet_peers").integer() == 1);

            AddTorrentParams back = AddTorrentParams.readResumeData(resume.bencode());
            assertEquals(n, back.peerNetworks());
        }
    }

    @Test
    public void readResumeDataRejectsGarbage() {
        try {
            AddTorrentParams.readResumeData("not bencode".getBytes());
            org.junit.Assert.fail("garbage is not resume data");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().startsWith("Invalid resume data"));
        }
    }

    @Test
    public void resumeDataOfALiveTorrentCarriesTheChoice() throws Exception {
        File save = folder.newFolder("save");
        File root = TestTorrents.content(save, "resume", "r.bin", 3 * TestTorrents.PIECE_SIZE);
        TorrentInfo ti = TestTorrents.torrentInfo(TestTorrents.builder(root).flags(TorrentBuilder.V1_ONLY));
        try (LoopbackSession s = LoopbackSession.start()) {
            CompletableFuture<Boolean> finished = s.expect(TorrentFinishedAlert.class);
            s.sm.download(ti, save, null, null, null, PeerNetworks.I2P_ONLY.flags());
            LoopbackSession.get(finished, "the torrent");
            TorrentHandle th = s.sm.find(ti.infoHashV1());

            CompletableFuture<byte[]> saved = s.expect(SaveResumeDataAlert.class, a -> true,
                    a -> AddTorrentParams.writeResumeData(a.params()).bencode());
            th.saveResumeData();
            byte[] resume = LoopbackSession.get(saved, "the resume data");
            assertEquals(PeerNetworks.I2P_ONLY, AddTorrentParams.readResumeData(resume).peerNetworks());
        }
    }

    @Test
    public void theHandleReportsTheChoiceAndItCannotBeChangedLater() throws Exception {
        File save = folder.newFolder("save");
        File root = TestTorrents.content(save, "handle", "h.bin", 3 * TestTorrents.PIECE_SIZE);
        TorrentInfo ti = TestTorrents.torrentInfo(TestTorrents.builder(root).flags(TorrentBuilder.V1_ONLY));
        try (LoopbackSession s = LoopbackSession.start()) {
            CompletableFuture<Boolean> finished = s.expect(TorrentFinishedAlert.class);
            s.sm.download(ti, save, null, null, null, PeerNetworks.I2P_ONLY.flags());
            LoopbackSession.get(finished, "the torrent");
            TorrentHandle th = s.sm.find(ti.infoHashV1());

            assertEquals(PeerNetworks.I2P_ONLY, th.peerNetworks());
            assertTrue(th.hasFlag(TorrentFlags.ALLOW_I2P_PEERS));
            assertFalse(th.hasFlag(TorrentFlags.ALLOW_CLEARNET_PEERS));
            assertFalse(th.isI2pTorrent());
            assertTrue(TorrentFlags.has(th.flags(), TorrentFlags.ALLOW_I2P_PEERS));

            // documented: the flags can only be set when adding the torrent
            th.setFlags(TorrentFlags.ALLOW_CLEARNET_PEERS);
            assertEquals(PeerNetworks.I2P_ONLY, th.peerNetworks());
            th.unsetFlags(TorrentFlags.ALLOW_I2P_PEERS);
            assertEquals(PeerNetworks.I2P_ONLY, th.peerNetworks());

            // identity of the handle
            TorrentHandle again = s.sm.find(ti.infoHashV1());
            assertEquals(th, again);
            assertEquals(th.hashCode(), again.hashCode());
            assertEquals(th.id(), again.id());
            assertEquals(ti.infoHashV1(), th.infoHashes().getV1());
            assertFalse(th.infoHashes().hasV2());
            assertNotEquals(th, null);
            assertNotEquals(th, "a handle");
            assertEquals(th, th);

            TorrentHandle invalid = new TorrentHandle(s.sm.swig().find_torrent(new com.frostwire.jlibtorrent.swig.sha1_hash()));
            assertFalse(invalid.hasFlag(TorrentFlags.PAUSED));
            assertEquals(PeerNetworks.AUTO, invalid.peerNetworks());
            assertFalse(invalid.isI2pTorrent());
            assertNotEquals(th, invalid);
        }
    }

    // ---- the effect on which peers a torrent accepts, over loopback TCP ----

    private static boolean acceptsClearnetPeer(LoopbackSession session, TorrentInfo ti) throws IOException {
        byte[] hash = Hex.decode(ti.infoHashV1().toHex());
        try (RawPeer peer = RawPeer.connect(session.listenPort())) {
            try {
                peer.handshake(hash);
                peer.send(RawPeer.INTERESTED, new byte[0]);
            } catch (IOException closed) {
                return false;
            }
            // a seeder unchokes an interested peer; a rejected connection is dropped instead
            return peer.readUntil(RawPeer.UNCHOKE) != null;
        }
    }

    private TorrentInfo seed(LoopbackSession s, String name, torrent_flags_t flags, boolean i2pSettingMixed)
            throws Exception {
        File save = folder.newFolder(name);
        File root = TestTorrents.content(save, name, name + ".bin", 3 * TestTorrents.PIECE_SIZE);
        TorrentInfo ti = TestTorrents.torrentInfo(TestTorrents.builder(root).flags(TorrentBuilder.V1_ONLY));
        CompletableFuture<Boolean> finished = s.expect(TorrentFinishedAlert.class, a -> a.handle().infoHash().equals(ti.infoHashV1()));
        s.sm.download(ti, save, null, null, null, flags);
        LoopbackSession.get(finished, "the torrent " + name);
        return ti;
    }

    /** A fresh session per case: libtorrent starts refusing repeated loopback connections after a few. */
    private boolean accepts(String name, torrent_flags_t flags, boolean allowI2pMixed) throws Exception {
        SettingsPack sp = new SettingsPack();
        sp.allowI2pMixed(allowI2pMixed);
        try (LoopbackSession s = LoopbackSession.start(false, sp)) {
            return acceptsClearnetPeer(s, seed(s, name, flags, allowI2pMixed));
        }
    }

    @Test
    public void aTorrentThatIsNotAnI2pTorrentTakesClearnetPeersByDefault() throws Exception {
        assertTrue(accepts("auto", new torrent_flags_t(), false));
    }

    @Test
    public void clearnetAloneAndMixedTakeClearnetPeers() throws Exception {
        assertTrue(accepts("clearnet", PeerNetworks.CLEARNET_ONLY.flags(), false));
        assertTrue(accepts("mixed", PeerNetworks.MIXED.flags(), false));
    }

    @Test
    public void i2pOnlyTurnsClearnetPeersAway() throws Exception {
        assertFalse(accepts("i2ponly", PeerNetworks.I2P_ONLY.flags(), false));
    }

    @Test
    public void anI2pTorrentInAutomaticModeIsI2pOnlyUnlessTheSettingAllowsMixing() throws Exception {
        assertFalse(accepts("i2ptorrent", TorrentFlags.I2P_TORRENT, false));
        assertTrue(accepts("i2ptorrentmixed", TorrentFlags.I2P_TORRENT, true));
    }

    @Test
    public void theExplicitFlagsWinOverI2pTorrentAndTheSetting() throws Exception {
        assertTrue(accepts("i2pclear", TorrentFlags.I2P_TORRENT.or_(PeerNetworks.CLEARNET_ONLY.flags()), false));
        assertTrue(accepts("i2pmixedflags", TorrentFlags.I2P_TORRENT.or_(PeerNetworks.MIXED.flags()), false));
        assertFalse(accepts("flagwins", PeerNetworks.I2P_ONLY.flags(), true));
    }

    @Test
    public void allowI2pMixedIsReadBackFromTheSession() {
        SettingsPack sp = new SettingsPack();
        sp.allowI2pMixed(true);
        try (LoopbackSession s = LoopbackSession.start(false, sp)) {
            assertTrue(s.sm.settings().allowI2pMixed());
        }
    }

    private static boolean connectsOut(TorrentHandle th, ServerSocket server, int waitMillis) throws IOException {
        server.setSoTimeout(waitMillis);
        th.connectPeer(new TcpEndpoint("127.0.0.1", server.getLocalPort()));
        try (Socket accepted = server.accept()) {
            return accepted.isConnected();
        } catch (SocketTimeoutException none) {
            return false;
        }
    }

    @Test
    public void connectPeerHonoursThePolicy() throws Exception {
        try (LoopbackSession s = LoopbackSession.start()) {
            TorrentInfo clear = seed(s, "outclear", PeerNetworks.CLEARNET_ONLY.flags(), false);
            try (ServerSocket server = new ServerSocket(0, 5, InetAddress.getByName("127.0.0.1"))) {
                assertTrue(connectsOut(s.sm.find(clear.infoHashV1()), server, 20000));
            }
            // a fresh server: the first torrent keeps retrying the first peer
            TorrentInfo i2p = seed(s, "outi2p", PeerNetworks.I2P_ONLY.flags(), false);
            try (ServerSocket server = new ServerSocket(0, 5, InetAddress.getByName("127.0.0.1"))) {
                assertFalse(connectsOut(s.sm.find(i2p.infoHashV1()), server, 4000));
            }
        }
    }

    @Test
    public void connectPeerToAnI2pDestinationDoesNotFailWithoutABridge() throws Exception {
        try (LoopbackSession s = LoopbackSession.start()) {
            TorrentInfo ti = seed(s, "outdest", PeerNetworks.I2P_ONLY.flags(), false);
            Sha256Hash dest = new Sha256Hash(TestTorrents.bytes(32, 7));
            // no SAM bridge is configured: libtorrent just has no way to connect
            s.sm.find(ti.infoHashV1()).connectPeer(dest);
            assertArrayEquals(TestTorrents.bytes(32, 7), Hex.decode(dest.toHex()));
            assertNotNull(s.sm.find(ti.infoHashV1()));
        }
    }
}
