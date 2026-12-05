package com.frostwire.jlibtorrent;

import com.frostwire.jlibtorrent.swig.libtorrent;
import com.frostwire.jlibtorrent.swig.torrent_flags_t;

/**
 * Flags controlling torrent startup behavior and operating modes.
 * <p>
 * {@code TorrentFlags} provides a collection of static flags used to configure how torrents
 * are added and started. These flags control important modes like seeding, pausing, sharing,
 * DHT participation, and other behaviors. Flags are combined using bitwise OR and passed via
 * {@code AddTorrentParams.flags()}.
 * <p>
 * <b>Common Torrent Operating Modes:</b>
 * <ul>
 *   <li><b>SEED_MODE:</b> Skip initial hash check (assume files are already valid)</li>
 *   <li><b>UPLOAD_MODE:</b> Don't download, only upload (for disk I/O error recovery)</li>
 *   <li><b>SHARE_MODE:</b> Download only as much as uploaded (ratio-limited mode)</li>
 *   <li><b>AUTO_MANAGED:</b> Let session queue and manage torrent automatically</li>
 *   <li><b>PAUSED:</b> Start in paused state (no connections until resumed)</li>
 * </ul>
 * <p>
 * <b>Using Torrent Flags:</b>
 * <pre>
 * AddTorrentParams params = new AddTorrentParams();
 *
 * // Add a flag (single flag)
 * params.flags(TorrentFlags.SEED_MODE);
 *
 * // Combine multiple flags using bitwise OR
 * torrent_flags_t flags = TorrentFlags.PAUSED
 *     .or(TorrentFlags.AUTO_MANAGED)
 *     .or(TorrentFlags.UPDATE_SUBSCRIBE);
 * params.flags(flags);
 *
 * // Check if a flag is set (using bitwise AND)
 * if ((flags.and(TorrentFlags.PAUSED).value() != 0)) {
 *     System.out.println(\"Torrent will start paused\");
 * }
 * </pre>
 * <p>
 * <b>Key Flags Explained:</b>
 * <pre>
 * SEED_MODE:
 *   - Assumes all files exist and match torrent hashes
 *   - Skips initial hash verification on startup
 *   - Significant speedup for known-valid files
 *   - If hash mismatch: auto-leaves seed mode and rechecks
 *   - Useful for: torrenting files you created, resumed downloads
 *
 * UPLOAD_MODE:
 *   - No piece requests made (won't download)
 *   - Only uploads available pieces
 *   - Auto-entered on disk I/O errors
 *   - Use when recovering from disk problems
 *   - If auto_managed: periodically tries to recover
 *
 * SHARE_MODE:
 *   - Downloads only as much as uploaded to swarm
 *   - Maintains upload/download ratio ~1.0
 *   - Used for ratio-conscious uploading
 *   - Maintains share ratio target (see settings_pack)
 *   - Don't modify priorities in share mode
 *
 * AUTO_MANAGED:
 *   - Session automatically queues and starts torrents
 *   - Default torrent ordering by add order
 *   - Automatically resumed/paused based on queue
 *   - For manual control: don't set this flag
 *   - See settings_pack for queue limits
 *
 * PAUSED:
 *   - Torrent added in paused state
 *   - No tracker or peer connections until resumed
 *   - Good for setting priorities before starting
 *   - Prevents race conditions with configuration
 * </pre>
 * <p>
 * <b>Advanced Flags:</b>
 * <pre>
 * // Stop when ready to download/seed
 * params.flags(TorrentFlags.STOP_WHEN_READY);
 * // Torrent will force-stop as soon as ready to download
 * // Useful for: checking files, moving to archive, etc
 *
 * // Super seeding mode (only have complete pieces available)
 * params.flags(TorrentFlags.SUPER_SEEDING);
 * // Optimizes seeding of rare content
 *
 * // Sequential download (pieces in order)
 * params.flags(TorrentFlags.SEQUENTIAL_DOWNLOAD);
 * // Good for: streaming, preview-first scenarios
 *
 * // DHT and peer exchange control
 * params.flags(TorrentFlags.DISABLE_DHT);
 * params.flags(TorrentFlags.DISABLE_PEX);
 * params.flags(TorrentFlags.DISABLE_LSD);
 * // Disable specific peer discovery methods
 * </pre>
 * <p>
 * <b>Network Features Control:</b>
 * <pre>
 * // Disable DHT for privacy (tracker only)
 * torrent_flags_t flags = TorrentFlags.DISABLE_DHT;
 *
 * // Disable peer exchange (for private torrents)
 * flags = flags.or(TorrentFlags.DISABLE_PEX);
 *
 * // Disable local service discovery (for privacy)
 * flags = flags.or(TorrentFlags.DISABLE_LSD);
 *
 * // IP filter policy for this torrent
 * torrent_flags_t withFilter = TorrentFlags.APPLY_IP_FILTER;
 * // (or leave unset to exempt from IP filter)
 * </pre>
 * <p>
 * <b>Tracker and Web Seed Override:</b>
 * <pre>
 * // Replace torrent's trackers with these
 * params.flags(TorrentFlags.OVERRIDE_TRACKERS);
 * params.trackers(...);  // Your tracker list replaces torrent's
 *
 * // Replace torrent's web seeds with these
 * params.flags(TorrentFlags.OVERRIDE_WEB_SEEDS);
 * params.webSeeds(...);  // Your web seeds replace torrent's
 *
 * // (Without these flags, new trackers/seeds are added to torrent's list)
 * </pre>
 * <p>
 * <b>Resume Data and Updates:</b>
 * <pre>
 * // Mark that resume data needs saving
 * torrent_flags_t flags = TorrentFlags.NEED_SAVE_RESUME;
 * // Cleared after successful save_resume_data()
 *
 * // Subscribe to torrent status updates
 * params.flags(TorrentFlags.UPDATE_SUBSCRIBE);
 * // Torrent included in post_torrent_updates() results
 * </pre>
 * <p>
 * <b>Practical Examples:</b>
 * <pre>
 * // Example 1: Add a new torrent, start paused and auto-managed
 * AddTorrentParams params = new AddTorrentParams();
 * params.flags(TorrentFlags.PAUSED.or(TorrentFlags.AUTO_MANAGED));
 * // Torrent will be queued, not started until previous torrents complete
 *
 * // Example 2: Seed-only (no downloading)
 * params.flags(TorrentFlags.SEED_MODE.or(TorrentFlags.UPLOAD_MODE));
 * // Torrent acts as seeder, won't download incomplete pieces
 *
 * // Example 3: Quick-start with resume data
 * params.flags(TorrentFlags.SEED_MODE);
 * params.resumeData(previousResumeData);
 * // Skips hash check + resumes from where it was
 *
 * // Example 4: Private torrent (no DHT/PEX/LSD)
 * torrent_flags_t privacy = TorrentFlags.DISABLE_DHT
 *     .or(TorrentFlags.DISABLE_PEX)
 *     .or(TorrentFlags.DISABLE_LSD);
 * params.flags(privacy);
 * // Uses only tracker and direct peer connections
 *
 * // Example 5: For-preview streaming
 * torrent_flags_t streaming = TorrentFlags.SEQUENTIAL_DOWNLOAD
 *     .or(TorrentFlags.AUTO_MANAGED);
 * params.flags(streaming);
 * // Downloads pieces in order for streaming playback
 * </pre>
 * <p>
 * <b>Flag Combinations and Interactions:</b>
 * <ul>
 *   <li>AUTO_MANAGED + PAUSED: Queues torrent for auto-starting</li>
 *   <li>SEED_MODE + UPLOAD_MODE: Complete seeder (no pieces to download)</li>
 *   <li>SHARE_MODE + SEQUENTIAL_DOWNLOAD: Doesn't work well (conflicting strategies)</li>
 *   <li>STOP_WHEN_READY: Cancels if already in data-transfer state</li>
 * </ul>
 *
 * @see AddTorrentParams#flags(torrent_flags_t) - Set flags when adding torrent
 * @see SessionManager#download(TorrentInfo, File) - Add torrent with default flags
 *
 * @author gubatron
 * @author aldenml
 */
public final class TorrentFlags {

    private TorrentFlags() {
    }

    /**
     * Seed mode: assume the torrent's files are complete and skip the initial file check. Each time a peer
     * requests a block, its piece is verified against the hash unless it was verified already; if a hash
     * fails, the torrent leaves seed mode and rechecks all its files.
     * <p>
     * Setting it on a torrent without metadata has no effect. It can only be set when adding the torrent,
     * never afterwards; it can be cleared afterwards.
     */
    public static final torrent_flags_t SEED_MODE = libtorrent.getSeed_mode();

    /**
     * Upload mode: the torrent makes no piece requests. libtorrent enters this state on disk I/O errors,
     * and takes an auto-managed torrent out of it periodically. It can also be used to avoid race
     * conditions while adjusting piece priorities before letting the torrent start downloading.
     * <p>
     * An auto-managed torrent eventually leaves upload mode however it got there; to control that
     * yourself, do not make the torrent auto-managed.
     */
    public static final torrent_flags_t UPLOAD_MODE = libtorrent.getUpload_mode();

    /**
     * Share mode: do not download the torrent for itself, only improve the share ratio. A torrent in share
     * mode tries never to download more than it uploads, so it downloads nothing when the swarm does not
     * demand enough upload capacity. It is meant to be safe to add any number of torrents to without
     * screening.
     * <p>
     * Piece priorities are set to 0 except for the pieces that get downloaded, so progress may read 100%
     * most of the time; do not change file or piece priorities of a torrent in share mode.
     */
    public static final torrent_flags_t SHARE_MODE = libtorrent.getShare_mode();

    /**
     * Whether the IP filter applies to this torrent. It is set by default; clear it to exempt a torrent
     * from filtering, for example an auto-update torrent.
     */
    public static final torrent_flags_t APPLY_IP_FILTER = libtorrent.getApply_ip_filter();

    /**
     * The torrent is paused: it does not connect to the tracker or to any peer until it is resumed. A
     * paused torrent that is also {@link #AUTO_MANAGED} can still be started at any time by libtorrent's
     * queuing logic.
     */
    public static final torrent_flags_t PAUSED = libtorrent.getPaused();

    /**
     * The torrent is queued, started and seeded automatically by libtorrent, in the order the torrents
     * were added; such a torrent should also be added {@link #PAUSED}. An auto-managed torrent may be
     * resumed at any point, however it was paused: to control that yourself, do not make it auto-managed.
     */
    public static final torrent_flags_t AUTO_MANAGED = libtorrent.getAuto_managed();
    /**
     * Only meaningful when adding a torrent: it is an error to add a torrent that is already in the
     * session. Without it, the handle of the existing torrent is returned. It is not saved in resume data.
     */
    public static final torrent_flags_t DUPLICATE_IS_ERROR = libtorrent.getDuplicate_is_error();

    /**
     * The torrent takes part in the state updates posted by {@code postTorrentUpdates()}. It is on by
     * default and is not saved in resume data.
     */
    public static final torrent_flags_t UPDATE_SUBSCRIBE = libtorrent.getUpdate_subscribe();

    /**
     * Super seeding (initial seeding) mode. It has no effect when the torrent is not a seed.
     */
    public static final torrent_flags_t SUPER_SEEDING = libtorrent.getSuper_seeding();

    /**
     * Sequential download: the piece picker picks pieces with low indices before pieces with high indices,
     * subject to which pieces the peer has and to its parole and prefer-whole-pieces modes. It is not
     * ideal for streaming media; for that see {@link TorrentHandle#setPieceDeadline(int, int)}.
     */
    public static final torrent_flags_t SEQUENTIAL_DOWNLOAD = libtorrent.getSequential_download();

    /**
     * The torrent is force-stopped (not auto-managed and paused) as soon as it becomes ready to download
     * or seed, which makes it possible to prepare a torrent, for example have its files checked, without
     * it starting to transfer. The flag is cleared when it fires. Downloading only the metadata counts as
     * downloading; to stop a torrent once it has its metadata, set all file priorities to not download
     * instead.
     * <p>
     * It is more robust to set it when adding the torrent than afterwards, and it avoids the race of
     * waiting for the state changed alert and then pausing.
     */
    public static final torrent_flags_t STOP_WHEN_READY = libtorrent.getStop_when_ready();

    // OVERRIDE_TRACKERS and OVERRIDE_WEB_SEEDS are gone: libtorrent 2.1 keeps trackers and web
    // seeds only in add_torrent_params, not in the torrent file, so there's nothing to override.

    /**
     * If this flag is set (which it is by default) the torrent will be
     * considered needing to save its resume data immediately as it's
     * added. New torrents that don't have any resume data should do that.
     * This flag is cleared by a successful call to save_resume_data()
     */
    public static final torrent_flags_t NEED_SAVE_RESUME = libtorrent.getNeed_save_resume();

    /**
     * Set this flag to disable DHT for this torrent. This lets you have the DHT
     * enabled for the whole client, and still have specific torrents not
     * participating in it. i.e. not announcing to the DHT nor picking up peers
     * from it.
     */
    public static final torrent_flags_t DISABLE_DHT = libtorrent.getDisable_dht();

    /**
     * Set this flag to disable local service discovery for this torrent.
     */
    public static final torrent_flags_t DISABLE_LSD = libtorrent.getDisable_lsd();

    /**
     * Set this flag to disable peer exchange for this torrent.
     */
    public static final torrent_flags_t DISABLE_PEX = libtorrent.getDisable_pex();    

    /**
     * Marks the torrent as an I2P torrent. When neither {@link #ALLOW_I2P_PEERS} nor
     * {@link #ALLOW_CLEARNET_PEERS} is set, an I2P torrent only uses I2P peers, unless the
     * {@code allow_i2p_mixed} setting is on, and any other torrent uses both I2P and clearnet peers.
     * It is set automatically when a torrent is added with at least one tracker whose host name ends
     * with {@code .i2p} (also by {@code AddTorrentParams.parseMagnetUri()} and when reading resume
     * data). Changing it on a running torrent does not disconnect peers that are already connected.
     * <p>
     * To say which peers a torrent may use, prefer {@link #ALLOW_I2P_PEERS} and
     * {@link #ALLOW_CLEARNET_PEERS}, or {@link PeerNetworks}.
     */
    public static final torrent_flags_t I2P_TORRENT = libtorrent.getI2p_torrent();

    /**
     * For hybrid (v1 and v2) torrents, skip the SHA-1 (v1) piece hash validation and verify only the
     * SHA-256 (v2) hashes. It cannot be changed after the torrent is added.
     */
    public static final torrent_flags_t DISABLE_V1_HASHES = libtorrent.getDisable_v1_hashes();

    /**
     * The torrent may use I2P peers. Together with {@link #ALLOW_CLEARNET_PEERS} it selects the peer
     * networks of this one torrent: only this flag means I2P only, only {@link #ALLOW_CLEARNET_PEERS}
     * means clearnet only, both mean mixed, none means automatic (see {@link #I2P_TORRENT}). When
     * either is set they take precedence over {@link #I2P_TORRENT} and the {@code allow_i2p_mixed}
     * setting. Clearnet is everything that is not I2P: TCP, uTP, WebRTC, web seeds, the DHT, local
     * service discovery and non-I2P trackers.
     * <p>
     * It can only be set when adding the torrent: {@code setFlags()} and {@code unsetFlags()} leave it
     * unchanged. To change it, remove the torrent and add it again with its resume data, which carries
     * the flag. Prefer {@link PeerNetworks} to combining the two flags by hand.
     */
    public static final torrent_flags_t ALLOW_I2P_PEERS = libtorrent.getAllow_i2p_peers();

    /**
     * The torrent may use clearnet peers (everything that is not I2P). See {@link #ALLOW_I2P_PEERS}
     * for how the two flags combine; like it, it can only be set when adding the torrent.
     */
    public static final torrent_flags_t ALLOW_CLEARNET_PEERS = libtorrent.getAllow_clearnet_peers();

    /**
     * Whether every bit of {@code flag} is set in {@code flags}, so callers need not know about
     * {@code and_()} and {@code nonZero()} of the native flag type.
     * <pre>{@code
     * boolean paused = TorrentFlags.has(handle.flags(), TorrentFlags.PAUSED);
     * }</pre>
     *
     * @param flags the flags to inspect, such as {@code TorrentHandle.flags()}
     * @param flag  one flag, or several that must all be set
     * @return true when all the bits of {@code flag} are set in {@code flags}
     */
    public static boolean has(torrent_flags_t flags, torrent_flags_t flag) {
        return flags.and_(flag).eq(flag);
    }

    /**
     * Every flag set: a mask that selects all flags, for {@link TorrentHandle#setFlags(torrent_flags_t,
     * torrent_flags_t)}.
     */
    public static final torrent_flags_t ALL = libtorrent.getAll();
}
