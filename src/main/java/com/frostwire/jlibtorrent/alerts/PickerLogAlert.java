package com.frostwire.jlibtorrent.alerts;

import com.frostwire.jlibtorrent.swig.picker_flags_t;
import com.frostwire.jlibtorrent.swig.picker_log_alert;

/**
 * This is posted when one or more blocks are picked by the piece picker,
 * assuming the verbose piece picker logging is enabled (see
 * picker_log_notification).
 *
 * @author gubatron
 * @author aldenml
 */
public final class PickerLogAlert extends PeerAlert<picker_log_alert> {

    PickerLogAlert(picker_log_alert alert) {
        super(alert);
    }

    /**
     * There were too many partially downloaded pieces (more than 1.5 per peer, or more than 2048 blocks of partials), so the picker was told to prioritize finishing them.
     */
    public static final picker_flags_t PARTIAL_RATIO = picker_log_alert.partial_ratio;
    /**
     * The picker first picked blocks from pieces that are already partially downloaded, to finish them before starting new ones.
     */
    public static final picker_flags_t PRIORITIZE_PARTIALS = picker_log_alert.prioritize_partials;
    /**
     * Partially downloaded pieces were visited in rarest-first order.
     */
    public static final picker_flags_t RAREST_FIRST_PARTIALS = picker_log_alert.rarest_first_partials;
    /**
     * The picker chose the pieces that the fewest peers have first.
     */
    public static final picker_flags_t RAREST_FIRST = picker_log_alert.rarest_first;
    /**
     * The picker chose the pieces that the most peers have first (rarest-first reversed).
     */
    public static final picker_flags_t REVERSE_RAREST_FIRST = picker_log_alert.reverse_rarest_first;
    /**
     * The picker chose from pieces the peer suggested with a suggest-piece message.
     */
    public static final picker_flags_t SUGGESTED_PIECES = picker_log_alert.suggested_pieces;
    /**
     * Sequential picking of the highest priority pieces.
     */
    public static final picker_flags_t PRIO_SEQUENTIAL_PIECES = picker_log_alert.prio_sequential_pieces;
    /**
     * Sequential download: pieces were picked in file order starting at the first piece still missing.
     */
    public static final picker_flags_t SEQUENTIAL_PIECES = picker_log_alert.sequential_pieces;
    /**
     * Defined by libtorrent as {@code reverse_pieces}, which the piece picker of this libtorrent version never sets. Note that this Java constant currently holds the native {@code time_critical} flag.
     */
    public static final picker_flags_t REVERSE_PIECES = picker_log_alert.time_critical;
    /**
     * Defined by libtorrent for time critical pieces (streaming deadlines), but not set by the piece picker of this libtorrent version.
     */
    public static final picker_flags_t TIME_CRITICAL = picker_log_alert.time_critical;
    /**
     * The picker chose pieces at random.
     */
    public static final picker_flags_t RANDOM_PIECES = picker_log_alert.random_pieces;
    /**
     * The picker was asked to prefer contiguous blocks of one piece, so the peer is given a run of adjacent blocks.
     */
    public static final picker_flags_t PREFER_CONTIGUOUS = picker_log_alert.prefer_contiguous;
    /**
     * Sequential download in reverse order, from the last piece backwards.
     */
    public static final picker_flags_t REVERSE_SEQUENTIAL = picker_log_alert.reverse_sequential;
    /**
     * Not enough blocks were found with the preferred strategy, so the picker used the backup list of blocks to fill the request.
     */
    public static final picker_flags_t BACKUP1 = picker_log_alert.backup1;
    /**
     * Defined by libtorrent but never set by the piece picker of this libtorrent version.
     */
    public static final picker_flags_t BACKUP2 = picker_log_alert.backup2;
    /**
     * End game mode: every block is already requested, so the picker chose blocks already requested from other peers.
     */
    public static final picker_flags_t END_GAME = picker_log_alert.end_game;
    /**
     * The picker preferred pieces in the same extent (a run of pieces that adds up to 4 MiB) as recently downloaded ones, to write sequentially to disk.
     */
    public static final picker_flags_t EXTENT_AFFINITY = picker_log_alert.extent_affinity;
    
    /**
     * This is a bitmask of which features were enabled for this particular
     * pick. The bits are defined in the picker_flags_t enum.
     *
     * @return the flags
     */
    public picker_flags_t pickerFlags() {
        return alert.getPicker_flags();
    }
}
