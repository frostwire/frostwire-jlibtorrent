package com.frostwire.jlibtorrent.alerts;

import com.frostwire.jlibtorrent.Sha1Hash;
import com.frostwire.jlibtorrent.swig.torrent_removed_alert;

/**
 * The ``torrent_removed_alert`` is posted whenever a torrent is removed. Since
 * the torrent handle in its baseclass will always be invalid (since the torrent
 * is already removed) it has the info hash as a member, to identify it.
 * It's posted when the ``status_notification`` bit is set in the alert_mask.
 * <p>
 * Even though the ``handle`` member doesn't point to an existing torrent anymore,
 * it is still useful for comparing to other handles, which may also no
 * longer point to existing torrents, but to the same non-existing torrents.
 * <p>
 * The ``torrent_handle`` acts as a ``weak_ptr``, even though its object no
 * longer exists, it can still compare equal to another weak pointer which
 * points to the same non-existent object.
 *
 * @author gubatron
 * @author aldenml
 */
public final class TorrentRemovedAlert extends TorrentAlert<torrent_removed_alert> {

    TorrentRemovedAlert(torrent_removed_alert alert) {
        super(alert);
    }

    /**
     * The best info-hash of the removed torrent: its v2 hash truncated to 160 bits if it has a v2 hash, otherwise the v1 hash. The handle of this alert is usually invalid, so this is how the torrent is identified.
     *
     * @return the info-hash
     */
    public Sha1Hash infoHash() {
        return new Sha1Hash(alert.getInfo_hashes().get_best());
    }
}
