package com.frostwire.jlibtorrent;

import com.frostwire.jlibtorrent.swig.settings_pack;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * The typed I2P and proxy accessors of {@link SettingsPack}, and {@link ProxyType}.
 *
 * @author gubatron
 * @author aldenml
 */
public class SettingsPackProxyI2pTest {

    @Test
    public void i2pRoundTrip() {
        SettingsPack sp = new SettingsPack();
        assertEquals("", sp.i2pHostname());
        assertSame(sp, sp.i2p("127.0.0.1", 7656));
        assertEquals("127.0.0.1", sp.i2pHostname());
        assertEquals(7656, sp.i2pPort());
        assertEquals("127.0.0.1", sp.getString(settings_pack.string_types.i2p_hostname.swigValue()));

        assertSame(sp, sp.i2pHostname("host"));
        assertSame(sp, sp.i2pPort(1234));
        assertEquals("host", sp.i2pHostname());
        assertEquals(1234, sp.i2pPort());

        assertSame(sp, sp.allowI2pMixed(true));
        assertTrue(sp.allowI2pMixed());
        sp.allowI2pMixed(false);
        assertFalse(sp.allowI2pMixed());

        assertSame(sp, sp.i2pInboundQuantity(4).i2pOutboundQuantity(5).i2pInboundLength(2).i2pOutboundLength(1));
        assertEquals(4, sp.i2pInboundQuantity());
        assertEquals(5, sp.i2pOutboundQuantity());
        assertEquals(2, sp.i2pInboundLength());
        assertEquals(1, sp.i2pOutboundLength());
        assertEquals(4, sp.getInteger(settings_pack.int_types.i2p_inbound_quantity.swigValue()));
        assertEquals(1, sp.getInteger(settings_pack.int_types.i2p_outbound_length.swigValue()));
    }

    @Test
    public void disablingI2pWithAnEmptyHostname() {
        SettingsPack sp = new SettingsPack().i2p("127.0.0.1", 7656);
        sp.i2pHostname("");
        assertEquals("", sp.i2pHostname());
    }

    @Test
    public void proxyRoundTrip() {
        SettingsPack sp = new SettingsPack();
        assertEquals(ProxyType.NONE, sp.proxyType());
        assertSame(sp, sp.proxy(ProxyType.SOCKS5_PW, "proxy.example.com", 1080));
        assertEquals(ProxyType.SOCKS5_PW, sp.proxyType());
        assertEquals("proxy.example.com", sp.proxyHostname());
        assertEquals(1080, sp.proxyPort());
        assertEquals(settings_pack.proxy_type_t.socks5_pw.swigValue(),
                sp.getInteger(settings_pack.int_types.proxy_type.swigValue()));

        assertSame(sp, sp.proxyCredentials("user", "secret"));
        assertEquals("user", sp.proxyUsername());
        assertEquals("secret", sp.proxyPassword());

        assertSame(sp, sp.proxyType(ProxyType.HTTP));
        assertSame(sp, sp.proxyHostname("h"));
        assertSame(sp, sp.proxyPort(8080));
        assertEquals(ProxyType.HTTP, sp.proxyType());
        assertEquals("h", sp.proxyHostname());
        assertEquals(8080, sp.proxyPort());

        sp.proxy(ProxyType.NONE, "", 0);
        assertEquals(ProxyType.NONE, sp.proxyType());
        assertEquals("", sp.proxyHostname());
        assertEquals(0, sp.proxyPort());
    }

    @Test
    public void proxyFlags() {
        SettingsPack sp = new SettingsPack();
        assertSame(sp, sp.proxyHostnames(false));
        assertFalse(sp.proxyHostnames());
        sp.proxyHostnames(true);
        assertTrue(sp.proxyHostnames());

        assertSame(sp, sp.proxyPeerConnections(false));
        assertFalse(sp.proxyPeerConnections());
        sp.proxyPeerConnections(true);
        assertTrue(sp.proxyPeerConnections());

        assertSame(sp, sp.proxyTrackerConnections(false));
        assertFalse(sp.proxyTrackerConnections());
        sp.proxyTrackerConnections(true);
        assertTrue(sp.proxyTrackerConnections());
        assertTrue(sp.getBoolean(settings_pack.bool_types.proxy_tracker_connections.swigValue()));
    }

    @Test
    public void proxyTypeMapping() {
        assertEquals(settings_pack.proxy_type_t.none.swigValue(), ProxyType.NONE.swig());
        assertEquals(settings_pack.proxy_type_t.socks4.swigValue(), ProxyType.SOCKS4.swig());
        assertEquals(settings_pack.proxy_type_t.socks5.swigValue(), ProxyType.SOCKS5.swig());
        assertEquals(settings_pack.proxy_type_t.socks5_pw.swigValue(), ProxyType.SOCKS5_PW.swig());
        assertEquals(settings_pack.proxy_type_t.http.swigValue(), ProxyType.HTTP.swig());
        assertEquals(settings_pack.proxy_type_t.http_pw.swigValue(), ProxyType.HTTP_PW.swig());
        assertEquals(6, ProxyType.I2P_PROXY.swig());
        for (ProxyType t : ProxyType.values()) {
            assertEquals(t, ProxyType.fromSwig(t.swig()));
            SettingsPack sp = new SettingsPack().proxyType(t);
            assertEquals(t, sp.proxyType());
        }
        try {
            ProxyType.fromSwig(99);
            fail();
        } catch (IllegalArgumentException expected) {
        }
    }

    @Test
    public void appliedToARealSession() {
        try (LoopbackSession ls = LoopbackSession.start()) {
            ls.sm.applySettings(new SettingsPack()
                    .proxy(ProxyType.SOCKS5_PW, "127.0.0.1", 1)
                    .proxyCredentials("u", "p")
                    .proxyPeerConnections(false)
                    .i2p("127.0.0.1", 7656).allowI2pMixed(true).i2pInboundLength(2));
            SettingsPack back = ls.sm.settings();
            assertEquals(ProxyType.SOCKS5_PW, back.proxyType());
            assertEquals("127.0.0.1", back.proxyHostname());
            assertEquals("u", back.proxyUsername());
            assertFalse(back.proxyPeerConnections());
            assertEquals("127.0.0.1", back.i2pHostname());
            assertEquals(7656, back.i2pPort());
            assertTrue(back.allowI2pMixed());
            assertEquals(2, back.i2pInboundLength());

            ls.sm.applySettings(new SettingsPack().proxy(ProxyType.NONE, "", 0).i2pHostname(""));
            back = ls.sm.settings();
            assertEquals(ProxyType.NONE, back.proxyType());
            assertEquals("", back.i2pHostname());
        }
    }
}
