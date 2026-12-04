package com.frostwire.jlibtorrent.alerts;

import com.frostwire.jlibtorrent.swig.socket_type_t;

/**
 *
 */
public enum SocketType {

    TCP(socket_type_t.tcp.swigValue()),
    SOCKS5(socket_type_t.socks5.swigValue()),
    HTTP(socket_type_t.http.swigValue()),
    UTP(socket_type_t.utp.swigValue()),
    I2P(socket_type_t.i2p.swigValue()),
    TCP_SSL(socket_type_t.tcp_ssl.swigValue()),
    SOCKS5_SSL(socket_type_t.socks5_ssl.swigValue()),
    HTTP_SSL(socket_type_t.http_ssl.swigValue()),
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
     * @return the native libtorrent value of this constant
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
