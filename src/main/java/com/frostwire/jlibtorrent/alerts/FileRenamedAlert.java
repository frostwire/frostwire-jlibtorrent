package com.frostwire.jlibtorrent.alerts;

import com.frostwire.jlibtorrent.swig.file_renamed_alert;

/**
 * This is posted as a response to a {@link com.frostwire.jlibtorrent.TorrentHandle#renameFile(int, String)}, if the rename
 * operation succeeds.
 *
 * @author gubatron
 * @author aldenml
 */
public final class FileRenamedAlert extends TorrentAlert<file_renamed_alert> {

    /**
     * Wraps an existing native libtorrent {@code file_renamed_alert} object. No copy is made.
     *
     * @param alert the native object to wrap
     */
    public FileRenamedAlert(file_renamed_alert alert) {
        super(alert);
    }

    /**
     * returns the new and previous file name, respectively.
     * <!-- libtorrent:file_renamed_alert::new_name -->
     */
    public String newName() {
        return alert.new_name();
    }

    /**
     * Refers to the index of the file that was renamed.
     *
     * @return the file index, counted from 0
     */
    public int index() {
        return alert.getIndex();
    }
}
