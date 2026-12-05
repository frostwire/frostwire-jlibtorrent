package com.frostwire.jlibtorrent.demo;

import com.frostwire.jlibtorrent.*;
import com.frostwire.jlibtorrent.alerts.Alert;
import com.frostwire.jlibtorrent.swig.torrent_flags_t;

import java.io.File;
import java.net.InetSocketAddress;
import java.net.Socket;

/**
 * Downloads a magnet link over I2P, and shows the per torrent choice of peer networks.
 *
 * <p>libtorrent has no I2P router inside. It talks to one over the SAM bridge, a plain TCP service
 * of the router: with i2pd enable {@code [sam]} in {@code i2pd.conf} (default port 7656), with the
 * Java I2P router start the "SAM application bridge" under Clients. The router must be running and
 * finished bootstrapping (a few minutes the first time).
 *
 * <p>The per torrent choice ({@link PeerNetworks}, libtorrent 2.1.4) is made when the torrent is
 * added and cannot change afterwards:
 * <ul>
 *   <li>{@code I2P_ONLY}: only I2P peers, no clearnet connection leaks your IP address;</li>
 *   <li>{@code CLEARNET_ONLY}: no I2P at all;</li>
 *   <li>{@code MIXED}: both;</li>
 *   <li>{@code AUTO}: a torrent with an .i2p tracker uses only I2P unless the session setting
 *       {@code allowI2pMixed} is on, any other torrent uses both.</li>
 * </ul>
 *
 * <p>Usage: {@code I2pTorrent <magnet-uri> [i2p|clearnet|mixed] [samHost] [samPort]}. Without a
 * magnet it only prints the flags for each choice (no router needed).
 *
 * @author gubatron
 */
public final class I2pTorrent {

    public static void main(String[] args) throws Exception {
        // 1. The flags of each choice, no router needed.
        for (PeerNetworks n : PeerNetworks.values()) {
            torrent_flags_t f = n.applyTo(new torrent_flags_t());
            System.out.println(n + ": allowsI2p=" + n.allowsI2p() + " allowsClearnet=" + n.allowsClearnet()
                    + " flags=" + f.to_int() + " -> " + PeerNetworks.fromFlags(f));
        }
        if (args.length == 0) {
            System.out.println("Pass a magnet uri to download it over I2P.");
            return;
        }

        String magnet = args[0];
        PeerNetworks networks = parse(args.length > 1 ? args[1] : "i2p");
        String host = args.length > 2 ? args[2] : "127.0.0.1";
        int port = args.length > 3 ? Integer.parseInt(args[3]) : 7656;

        if (networks.allowsI2p() && !samReachable(host, port)) {
            System.err.println("No SAM bridge at " + host + ":" + port + ". Start i2pd or the Java I2P router first.");
            return;
        }

        // 2. The session: where the router is, and how many tunnels to use.
        SettingsPack sp = new SettingsPack()
                .i2pHostname(host)
                .i2pPort(port)
                .allowI2pMixed(networks == PeerNetworks.MIXED)
                .i2pInboundQuantity(2)
                .i2pOutboundQuantity(2);

        SessionManager s = new SessionManager();
        s.addListener(new AlertListener() {
            @Override
            public int[] types() {
                return null;
            }

            @Override
            public void alert(Alert<?> alert) {
                // I2P errors (router not ready, SAM refused) arrive as alerts
                if (alert.type().name().startsWith("I2P")) {
                    System.out.println("I2P: " + alert.message());
                }
            }
        });
        s.start(new SessionParams(sp));

        // 3. Add the torrent with the chosen networks.
        File dir = new File(System.getProperty("java.io.tmpdir"), "jlibtorrent-i2p-demo");
        dir.mkdirs();
        s.download(magnet, dir, networks.applyTo(new torrent_flags_t()));

        // 4. Watch the peers: which ones came over I2P.
        for (int i = 0; i < 120; i++) {
            Thread.sleep(1000);
            for (TorrentHandle th : s.getTorrentHandles()) {
                int i2p = 0;
                int clear = 0;
                for (PeerInfo p : th.peerInfo()) {
                    if (p.isI2p()) {
                        i2p++;
                        if (i2p == 1) {
                            System.out.println("first I2P peer: " + p.i2pAddress());
                        }
                    } else {
                        clear++;
                    }
                }
                System.out.println(th.peerNetworks() + " i2pTorrent=" + th.isI2pTorrent()
                        + " peers: i2p=" + i2p + " clearnet=" + clear
                        + " progress=" + (int) (th.status().progress() * 100) + "%");
            }
        }
        s.stop();
    }

    private static PeerNetworks parse(String s) {
        switch (s) {
            case "clearnet":
                return PeerNetworks.CLEARNET_ONLY;
            case "mixed":
                return PeerNetworks.MIXED;
            case "auto":
                return PeerNetworks.AUTO;
            default:
                return PeerNetworks.I2P_ONLY;
        }
    }

    private static boolean samReachable(String host, int port) {
        try (Socket sock = new Socket()) {
            sock.connect(new InetSocketAddress(host, port), 2000);
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
