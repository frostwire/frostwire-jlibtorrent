package com.frostwire.jlibtorrent.alerts;

import com.frostwire.jlibtorrent.TcpEndpoint;
import com.frostwire.jlibtorrent.swig.incoming_connection_alert;
import com.frostwire.jlibtorrent.swig.socket_type_t;

/**
 * The incoming connection alert is posted every time we successfully accept
 * an incoming connection, through any mean. The most straigh-forward ways
 * of accepting incoming connections are through the TCP listen socket and
 * the UDP listen socket for uTP sockets. However, connections may also be
 * accepted ofer a Socks5 or i2p listen socket, or via a torrent specific
 * listen socket for SSL torrents.
 *
 * @author gubatron
 * @author aldenml
 */
public final class IncomingConnectionAlert extends AbstractAlert<incoming_connection_alert> {

    IncomingConnectionAlert(incoming_connection_alert alert) {
        super(alert);
    }

    /**
     * Tells you what kind of socket the connection was accepted.
     *
     * @return the socket type
     */
    @SuppressWarnings("unused")
    public SocketType socketType() {
        socket_type_t socketType = alert.getSocket_type();
        return SocketType.fromSwig(socketType.swigValue());
    }

    /**
     * It is the IP address and port the connection came from.
     *
     * @return the endpoint
     */
    public TcpEndpoint endpoint() {
        return new TcpEndpoint(alert.get_endpoint());
    }

    /**
     * The kind of socket an incoming connection was accepted on.
     */
    public enum SocketType {

        /**
         * no socket instantiated.
         */
        NONE(0),

        /**
         * A plain TCP connection.
         */
        TCP(1),

        /**
         * A connection through a SOCKS5 proxy.
         */
        SOCKS5(2),

        /**
         * A connection through an HTTP proxy.
         */
        HTTP(3),

        /**
         * A uTP connection (BitTorrent over UDP).
         */
        UTP(4),

        /**
         * A connection through the I2P network.
         */
        I2P(5),

        /**
         * A TCP connection secured with SSL (SSL torrents).
         */
        SSL_TCP(6),

        /**
         * A SOCKS5 proxied connection secured with SSL.
         */
        SSL_SOCKS5(7),

        /**
         * Like SSL_HTTP.
         */
        HTTPS(8),

        /**
         * A uTP connection secured with SSL.
         */
        SSL_UTP(9),

        /**
         * A native value jlibtorrent does not know, for example one added by a newer libtorrent.
         */
        UNKNOWN(-1);

        SocketType(int swigValue) {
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
        public static SocketType fromSwig(int swigValue) {
            SocketType[] enumValues = SocketType.class.getEnumConstants();
            for (SocketType ev : enumValues) {
                if (ev.swig() == swigValue) {
                    return ev;
                }
            }
            return UNKNOWN;
        }
    }
}
