package com.frostwire.jlibtorrent.alerts;

import com.frostwire.jlibtorrent.swig.unwanted_block_alert;

/**
 * This alert is generated when a block is received that was not requested or
 * whose request timed out.
 *
 * @author gubatron
 * @author aldenml
 */
public final class UnwantedBlockAlert extends PeerAlert<unwanted_block_alert> {

    UnwantedBlockAlert(unwanted_block_alert alert) {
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
