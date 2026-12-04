package com.frostwire.jlibtorrent.alerts;

import com.frostwire.jlibtorrent.swig.tracker_reply_alert;

/**
 * This alert is only for informational purpose. It is generated when a tracker announce
 * succeeds. It is generated regardless what kind of tracker was used, be it UDP, HTTP or
 * the DHT.
 *
 * @author gubatron
 * @author aldenml
 */
public final class TrackerReplyAlert extends TrackerAlert<tracker_reply_alert> {

    /**
     * tells how many peers the tracker returned in this response. This is not expected to be greater than the <code>num_want</code> settings. These are not necessarily all new peers, some of them may already be connected.
     * <!-- libtorrent:tracker_reply_alert::num_peers -->
     */
    public TrackerReplyAlert(tracker_reply_alert alert) {
        super(alert);
    }

    /**
     * Tells how many peers the tracker returned in this response. This is
     * not expected to be more thant the ``num_want`` settings. These are not necessarily
     * all new peers, some of them may already be connected.
     *
     * @return the number of peers
     */
    public int numPeers() {
        return alert.getNum_peers();
    }
}
