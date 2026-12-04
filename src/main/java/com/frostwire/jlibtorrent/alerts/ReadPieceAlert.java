package com.frostwire.jlibtorrent.alerts;

import com.frostwire.jlibtorrent.ErrorCode;
import com.frostwire.jlibtorrent.swig.read_piece_alert;

/**
 * This alert is posted when the asynchronous read operation initiated by
 * a call to {@link com.frostwire.jlibtorrent.TorrentHandle#readPiece(int)}
 * is completed. If the read failed, the torrent
 * is paused and an error state is set and the buffer member of the alert
 * is 0. If successful,  points to a buffer containing all the data
 * of the piece.  is the piece index that was read. 
 * is the number of bytes that was read.
 * <p>
 * If the operation fails,  will indicate what went wrong.
 *
 * @author gubatron
 * @author aldenml
 */
public final class ReadPieceAlert extends TorrentAlert<read_piece_alert> {

    ReadPieceAlert(read_piece_alert alert) {
        super(alert);
    }

    /**
     * Why the read failed. Empty if the read succeeded.
     *
     * @return the error
     */
    public ErrorCode error() {
        return new ErrorCode(alert.getError());
    }

    /**
     * Address of the native buffer that holds the data of the piece, or 0 if the read failed.
     * <p>
     * Advanced use only: the memory belongs to libtorrent and is released with the alert, do not keep the pointer after that.
     *
     * @return the native buffer address
     */
    public long bufferPtr() {
        return alert.buffer_ptr();
    }

    /**
     * Index of the piece that was read, counted from 0.
     *
     * @return the piece index
     */
    public int piece() {
        return alert.getPiece();
    }

    /**
     * Number of bytes that were read, the size of the piece.
     * <p>
     * Unit: bytes.
     *
     * @return the size in bytes
     */
    public int size() {
        return alert.getSize();
    }
}
