package com.frostwire.jlibtorrent.alerts;

import com.frostwire.jlibtorrent.swig.socket_type_t;

/**
 * The kind of transport a peer connection uses: how the peer is reached, and whether the connection is wrapped in SSL.
 */
public enum SocketType {

    /**
     * A plain TCP connection.
     */
    TCP(socket_type_t.tcp.swigValue()),
    /**
     * A connection through a SOCKS5 proxy.
     */
    SOCKS5(socket_type_t.socks5.swigValue()),
    /**
     * A connection through an HTTP proxy.
     */
    HTTP(socket_type_t.http.swigValue()),
    /**
     * A uTP connection (BitTorrent over UDP).
     */
    UTP(socket_type_t.utp.swigValue()),
    /**
     * A connection through the I2P network.
     */
    I2P(socket_type_t.i2p.swigValue()),
    /**
     * A TCP connection secured with SSL (SSL torrents).
     */
    TCP_SSL(socket_type_t.tcp_ssl.swigValue()),
    /**
     * A SOCKS5 proxied connection secured with SSL.
     */
    SOCKS5_SSL(socket_type_t.socks5_ssl.swigValue()),
    /**
     * An HTTP proxied connection secured with SSL.
     */
    HTTP_SSL(socket_type_t.http_ssl.swigValue()),
    /**
     * A uTP connection secured with SSL.
     */
    UTP_SSL(socket_type_t.utp_ssl.swigValue()),
    /**
     * A WebRTC data channel to a WebTorrent peer (libtorrent 2.1).
     */
    RTC(socket_type_t.rtc.swigValue()),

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
