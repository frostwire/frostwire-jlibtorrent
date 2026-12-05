package com.frostwire.jlibtorrent;

import com.frostwire.jlibtorrent.swig.settings_pack;

/**
 * The kind of proxy libtorrent sends its connections through, the value of
 * {@link SettingsPack#proxyType()}.
 * <pre>{@code
 * SettingsPack sp = new SettingsPack()
 *         .proxyType(ProxyType.SOCKS5_PW)
 *         .proxyHostname("proxy.example.org")
 *         .proxyPort(1080)
 *         .proxyUsername("user")
 *         .proxyPassword("secret");
 * session.applySettings(sp);
 * }</pre>
 */
public enum ProxyType {

    /**
     * No proxy: the default.
     */
    NONE(settings_pack.proxy_type_t.none),

    /**
     * A SOCKS4 proxy, used for peer connections only.
     */
    SOCKS4(settings_pack.proxy_type_t.socks4),

    /**
     * A SOCKS5 proxy without authentication.
     */
    SOCKS5(settings_pack.proxy_type_t.socks5),

    /**
     * A SOCKS5 proxy that needs the user name and password of the settings.
     */
    SOCKS5_PW(settings_pack.proxy_type_t.socks5_pw),

    /**
     * An HTTP proxy, which is used for tracker and web seed connections, and for peers through the
     * CONNECT method, without authentication.
     */
    HTTP(settings_pack.proxy_type_t.http),

    /**
     * An HTTP proxy that needs the user name and password of the settings.
     */
    HTTP_PW(settings_pack.proxy_type_t.http_pw);

    private final settings_pack.proxy_type_t type;

    ProxyType(settings_pack.proxy_type_t type) {
        this.type = type;
    }

    /**
     * The value libtorrent stores in the {@code proxy_type} setting.
     *
     * @return the native value
     */
    public int value() {
        return type.swigValue();
    }

    /**
     * Whether this kind of proxy uses the user name and password settings.
     *
     * @return true for {@link #SOCKS5_PW} and {@link #HTTP_PW}
     */
    public boolean needsAuthentication() {
        return this == SOCKS5_PW || this == HTTP_PW;
    }

    /**
     * The kind of proxy for a {@code proxy_type} setting value.
     *
     * @param value the native value, as in {@code SettingsPack.getInteger(...)}
     * @return the matching kind
     * @throws IllegalArgumentException if no proxy type has that value
     */
    public static ProxyType fromValue(int value) {
        for (ProxyType t : values()) {
            if (t.type.swigValue() == value) {
                return t;
            }
        }
        throw new IllegalArgumentException("No proxy type with value " + value);
    }
}
