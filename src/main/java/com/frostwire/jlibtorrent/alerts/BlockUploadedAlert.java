package com.frostwire.jlibtorrent.alerts;

import com.frostwire.jlibtorrent.swig.block_uploaded_alert;

/**
 * This alert is posted when a block intended to be sent to a peer is placed in the
 * send buffer. Note that if the connection is closed before the send buffer is sent,
 * the alert may be posted without the bytes having been sent to the peer.
 * It belongs to the ``progress_notification`` category.
 *
 * @author gubatron
 * @author aldenml
 */
public final class BlockUploadedAlert extends PeerAlert<block_uploaded_alert> {

    BlockUploadedAlert(block_uploaded_alert alert) {
        super(alert);
    }

    /**
     * Index of the block inside its piece, counted from 0.
     * <p>
     * A block is the unit of a piece request, 16 KiB (16384 bytes) except possibly the last block of a torrent.
     *
     * @return the zero based block index within the piece
     */
    public int blockIndex() {
        return alert.getBlock_index();
    }

    /**
     * Index of the piece this refers to, counted from 0 in torrent piece order.
     *
     * @return the zero based piece index
     */
    public int pieceIndex() {
        return alert.getPiece_index();
    }
}
