package com.frostwire.jlibtorrent;

import com.frostwire.jlibtorrent.swig.session_params;
import com.frostwire.jlibtorrent.swig.settings_pack;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * jlibtorrent identifies itself to peers as -FWnnnn- (FrostWire), not as libtorrent (-LTnnnn-),
 * unless the application sets its own peer id fingerprint.
 */
public final class PeerFingerprintTest {

    private static final int FINGERPRINT = settings_pack.string_types.peer_fingerprint.swigValue();

    private static SettingsPack quiet(SettingsPack sp) {
        // no network side effects: loopback only, nothing announced or mapped
        sp.listenInterfaces("127.0.0.1:0");
        sp.setBoolean(settings_pack.bool_types.enable_dht.swigValue(), false);
        sp.setBoolean(settings_pack.bool_types.enable_lsd.swigValue(), false);
        sp.setBoolean(settings_pack.bool_types.enable_upnp.swigValue(), false);
        sp.setBoolean(settings_pack.bool_types.enable_natpmp.swigValue(), false);
        return sp;
    }

    private static String startedFingerprint(SessionParams params) {
        SessionManager sm = new SessionManager();
        try {
            sm.start(params);
            return sm.settings().getString(FINGERPRINT);
        } finally {
            sm.stop();
        }
    }

    @Test
    public void testHelperReproducesLibtorrentsDefaultWithTheFrostWirePrefix() {
        String libtorrentDefault = new session_params().getSettings().get_str(FINGERPRINT);
        assertTrue(libtorrentDefault, libtorrentDefault.startsWith("-LT"));
        assertEquals(libtorrentDefault, SessionManager.peerFingerprint("LT"));
        assertEquals("-FW" + libtorrentDefault.substring(3), SessionManager.peerFingerprint("FW"));
    }

    @Test
    public void testDefaultSessionIdentifiesAsFrostWire() {
        SessionParams params = new SessionParams();
        quiet(params.getSettings());
        assertEquals(SessionManager.peerFingerprint("FW"), startedFingerprint(params));
    }

    @Test
    public void testSessionStartedFromASparsePackIdentifiesAsFrostWire() {
        SessionParams params = new SessionParams(quiet(new SettingsPack()));
        assertEquals(SessionManager.peerFingerprint("FW"), startedFingerprint(params));
    }

    @Test
    public void testAnApplicationsOwnFingerprintIsKept() {
        SettingsPack sp = quiet(new SettingsPack());
        sp.setString(FINGERPRINT, "-XY1234-");
        assertEquals("-XY1234-", startedFingerprint(new SessionParams(sp)));
    }
}
