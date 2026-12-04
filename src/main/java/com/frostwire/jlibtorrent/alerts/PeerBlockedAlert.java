package com.frostwire.jlibtorrent.alerts;

import com.frostwire.jlibtorrent.swig.peer_blocked_alert;

/**
 * This alert is posted when an incoming peer connection, or a peer that's about to be added
 * to our peer list, is blocked for some reason. This could be any of:
 * <p>
 * * the IP filter
 * * i2p mixed mode restrictions (a normal peer is not allowed on an i2p swarm)
 * * the port filter
 * * the peer has a low port and ``no_connect_privileged_ports`` is enabled
 * * the protocol of the peer is blocked (uTP/TCP blocking)
 *
 * @author gubatron
 * @author aldenml
 */
public final class PeerBlockedAlert extends TorrentAlert<peer_blocked_alert> {

    PeerBlockedAlert(peer_blocked_alert alert) {
        super(alert);
    }

    /**
     * The reason for the peer being blocked.
     *
     * @return the reason for the peer being blocked
     */
    public Reason reason() {
        return Reason.fromSwig(alert.getReason());
    }

    /**
     * Why a peer was blocked.
     */
    public enum Reason {

        /**
         * The peer address is blocked by the IP filter of the session.
         */
        IP_FILTER(peer_blocked_alert.reason_t.ip_filter.swigValue()),

        /**
         * The peer port is blocked by the port filter of the session.
         */
        PORT_FILTER(peer_blocked_alert.reason_t.port_filter.swigValue()),

        /**
         * The torrent is an I2P torrent and the {@code allow_i2p_mixed} setting is off, so regular (non-I2P) peers are not added.
         */
        I2P_MIXED(peer_blocked_alert.reason_t.i2p_mixed.swigValue()),

        /**
         * The {@code no_connect_privileged_ports} setting is on and the peer uses a privileged port (below 1024).
         */
        PRIVILEGED_PORTS(peer_blocked_alert.reason_t.privileged_ports.swigValue()),

        /**
         * An incoming uTP connection was rejected because {@code enable_incoming_utp} is off.
         */
        UTP_DISABLED(peer_blocked_alert.reason_t.utp_disabled.swigValue()),

        /**
         * An incoming TCP connection was rejected because {@code enable_incoming_tcp} is off.
         */
        TCP_DISABLED(peer_blocked_alert.reason_t.tcp_disabled.swigValue()),

        /**
         * An incoming connection was rejected because it arrived on a local interface that is not allowed (for example incoming connections are disabled on that interface).
         */
        INVALID_LOCAL_INTERFACE(peer_blocked_alert.reason_t.invalid_local_interface.swigValue()),

        /**
         * A native value jlibtorrent does not know, for example one added by a newer libtorrent.
         */
        UNKNOWN(-1);

        Reason(int swigValue) {
            this.swigValue = swigValue;
        }

        private final int swigValue;

        /**
         * The native libtorrent numeric value of this constant.
         *
         * @return the native value
         */
        public int swig() {
            return swigValue;
        }

        /**
         * Finds the constant for a native libtorrent value.
         *
         * @param swigValue the native value
         * @return the matching constant, or {@code UNKNOWN} if jlibtorrent does not know the value (for example one added by a newer libtorrent)
         */
        public static Reason fromSwig(int swigValue) {
            Reason[] enumValues = Reason.class.getEnumConstants();
            for (Reason ev : enumValues) {
                if (ev.swig() == swigValue) {
                    return ev;
                }
            }
            return UNKNOWN;
        }
    }
}
