package com.frostwire.jlibtorrent.alerts;

import com.frostwire.jlibtorrent.Vectors;
import com.frostwire.jlibtorrent.swig.file_progress_alert;
import com.frostwire.jlibtorrent.swig.int64_vector;

/**
 * posted when torrent_handle::post_file_progress() is called
 * <!-- libtorrent:file_progress_alert -->
 */
public class FileProgressAlert extends TorrentAlert<file_progress_alert> {
    /**
     * Wraps an existing native libtorrent {@code file_progress_alert} object. No copy is made.
     *
     * @param fileProgressAlert the native object to wrap
     */
    public FileProgressAlert(file_progress_alert fileProgressAlert) {
        super(fileProgressAlert);
    }
    /**
     * the list of the files in the torrent
     */
    public long[] getFiles() {
        int64_vector files = alert.get_files();
        return Vectors.int64_vector2longs(files);
    }
}
