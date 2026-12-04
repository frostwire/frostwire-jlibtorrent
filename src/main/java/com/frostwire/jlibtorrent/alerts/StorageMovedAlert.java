package com.frostwire.jlibtorrent.alerts;

import com.frostwire.jlibtorrent.swig.storage_moved_alert;

/**
 * This alert is generated when all the disk IO has completed and the
 * files have been moved, as an effect of a call to {@link com.frostwire.jlibtorrent.TorrentHandle#moveStorage}. This
 * is useful to synchronize with the actual disk. The  member is the new path of
 * the storage.
 *
 * @author gubatron
 * @author aldenml
 */
public final class StorageMovedAlert extends TorrentAlert<storage_moved_alert> {

    /**
     * Wraps an existing native libtorrent {@code storage_moved_alert} object. No copy is made.
     *
     * @param alert the native object to wrap
     */
    public StorageMovedAlert(storage_moved_alert alert) {
        super(alert);
    }

    /**
     * the path the torrent was moved to and from, respectively.
     * <!-- libtorrent:storage_moved_alert::storage_path -->
     */
    public String storagePath() {
        return alert.storage_path();
    }
}
