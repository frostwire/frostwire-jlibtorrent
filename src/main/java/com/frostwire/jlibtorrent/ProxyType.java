package com.frostwire.jlibtorrent;

import com.frostwire.jlibtorrent.swig.settings_pack;

/**
 * The kind of proxy the session uses, the high level view of libtorrent's
 * {@code settings_pack::proxy_type_t}.
 * <p>
 * <pre>{@code
 * SettingsPack sp = new SettingsPack()
 *     .proxy(ProxyType.SOCKS5_PW, "127.0.0.1", 1080)
 *     .proxyCredentials("user", "secret");
 * sessionManager.applySettings(sp);
 *
 * ProxyType t = ProxyType.fromSwig(sp.getInteger(settings_pack.int_types.proxy_type.swigValue()));
 * }</pre>
 *
 * @author gubatron
 * @author aldenml
 */
public enum ProxyType {

    /**
     * No proxy server is used and all other proxy settings are ignored.
     */
    NONE(settings_pack.proxy_type_t.none.swigValue()),

    /**
     * A SOCKS4 proxy, the username (see {@link SettingsPack#proxyCredentials}) is sent as user id.
     */
    SOCKS4(settings_pack.proxy_type_t.socks4.swigValue()),

    /**
     * A SOCKS5 proxy without authentication.
     */
    SOCKS5(settings_pack.proxy_type_t.socks5.swigValue()),

    /**
     * A SOCKS5 proxy that requires a username and password.
     */
    SOCKS5_PW(settings_pack.proxy_type_t.socks5_pw.swigValue()),

    /**
     * An HTTP proxy, only for tracker and web seed connections, without authentication.
     */
    HTTP(settings_pack.proxy_type_t.http.swigValue()),

    /**
     * An HTTP proxy that requires a username and password.
     */
    HTTP_PW(settings_pack.proxy_type_t.http_pw.swigValue()),

    /**
     * An I2P proxy server using the SAM bridge, configured with the i2p settings
     * (see {@link SettingsPack#i2p(String, int)}). It is {@code settings_pack::i2p_proxy}, which
     * the native glue does not list in {@code proxy_type_t}.
     */
    I2P_PROXY(6);

    private final int value;

    ProxyType(int value) {
        this.value = value;
    }

    /**
     * @return the native {@code proxy_type_t} value stored in the {@code proxy_type} setting
     */
    public int swig() {
        return value;
    }

    /**
     * @param value a native {@code proxy_type_t} value
     * @return the matching type
     * @throws IllegalArgumentException if the value is unknown
     */
    public static ProxyType fromSwig(int value) {
        for (ProxyType t : values()) {
            if (t.value == value) {
                return t;
            }
        }
        throw new IllegalArgumentException("No ProxyType with value " + value);
    }
}
