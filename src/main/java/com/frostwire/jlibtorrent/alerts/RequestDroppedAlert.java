package com.frostwire.jlibtorrent.alerts;

import com.frostwire.jlibtorrent.swig.request_dropped_alert;

/**
 * This alert is generated when a peer rejects or ignores a piece request.
 *
 * @author gubatron
 * @author aldenml
 */
public final class RequestDroppedAlert extends PeerAlert<request_dropped_alert> {

    /**
     * Wraps an existing native libtorrent {@code request_dropped_alert} object. No copy is made.
     *
     * @param alert the native object to wrap
     */
    public RequestDroppedAlert(request_dropped_alert alert) {
        super(alert);
    }

    /**
     * Index of the block inside its piece, counted from 0.
     * <p>
     * A block is the unit of a piece request, 16 KiB (16384 bytes) except possibly the last block of a torrent.
     *
     * @return the zero based block index within the piece
     */
    public int getBlockIndex() {
        return alert.getBlock_index();
    }

    /**
     * Index of the piece this refers to, counted from 0 in torrent piece order.
     *
     * @return the zero based piece index
     */
    public int getPieceIndex() {
        return alert.getPiece_index();
    }
}
