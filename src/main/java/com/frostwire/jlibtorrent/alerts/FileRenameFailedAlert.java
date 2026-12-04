package com.frostwire.jlibtorrent.alerts;

import com.frostwire.jlibtorrent.ErrorCode;
import com.frostwire.jlibtorrent.swig.file_rename_failed_alert;

/**
 * This is posted as a response to a torrent_handle::rename_file() call, if the rename
 * operation failed.
 *
 * @author gubatron
 * @author aldenml
 */
public final class FileRenameFailedAlert extends TorrentAlert<file_rename_failed_alert> {

    /**
     * Wraps an existing native libtorrent {@code file_rename_failed_alert} object. No copy is made.
     *
     * @param alert the native object to wrap
     */
    public FileRenameFailedAlert(file_rename_failed_alert alert) {
        super(alert);
    }

    /**
     * refers to the index of the file that was supposed to be renamed.
     *
     * @return the file index, counted from 0
     */
    public int getIndex() {
        return alert.getIndex();
    }

    /**
     * is the error code returned from the filesystem.
     *
     * @return the error the filesystem returned
     */
    public ErrorCode getError() {
        return new ErrorCode(alert.getError());
    }
}
