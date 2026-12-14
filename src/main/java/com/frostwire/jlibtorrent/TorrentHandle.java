package com.frostwire.jlibtorrent;

import com.frostwire.jlibtorrent.swig.*;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Handle to a torrent currently active in the session.
 * <p>
 * {@code TorrentHandle} is your primary interface for controlling a single torrent.
 * Once a torrent has been added to a , you interact with it
 * through a TorrentHandle. You can use it to:
 * <ul>
 *   <li>Query torrent status (progress, speed, peers, errors)</li>
 *   <li>Control playback (pause, resume)</li>
 *   <li>Manage file priorities</li>
 *   <li>Move storage location</li>
 *   <li>Add pieces manually (for P2P streaming or direct data injection)</li>
 *   <li>Save resume data</li>
 *   <li>Manage peers and connections</li>
 * </ul>
 * <p>
 * <b>Getting a TorrentHandle:</b>
 * <pre>
 * // From an ADD_TORRENT alert
 * AddTorrentAlert alert = (AddTorrentAlert) alert;
 * TorrentHandle th = alert.handle();
 *
 * // From SessionManager by info-hash
 * Sha1Hash hash = torrentInfo.infoHashV1();
 * TorrentHandle th = sm.find(hash);
 *
 * // From SessionManager - get all torrents
 * for (TorrentHandle th : sm.getTorrentHandles()) {
 *     // ...
 * }
 * </pre>
 * <p>
 * <b>Querying Status:</b>
 * <pre>
 * TorrentHandle th = ...;
 *
 * // Efficient status query - includes most info you need
 * TorrentStatus status = th.status();
 *
 * System.out.println("Progress: " + (status.progress() * 100) + "%");
 * System.out.println("Speed: " + status.downloadRate() / 1024 + " KB/s");
 * System.out.println("Peers: " + status.numPeers());
 * System.out.println("Downloaded: " + status.totalDone() + " bytes");
 *
 * if (status.isFinished()) {
 *     System.out.println("Download complete!");
 * }
 * </pre>
 * <p>
 * <b>Controlling Download:</b>
 * <pre>
 * TorrentHandle th = ...;
 *
 * // Pause the torrent
 * th.pause();
 *
 * // Resume after pausing
 * th.resume();
 *
 * // Change file priorities (only download specific files)
 * Priority[] priorities = {
 *     Priority.NORMAL,  // Download file 0
 *     Priority.IGNORE,  // Skip file 1
 *     Priority.NORMAL   // Download file 2
 * };
 * th.prioritizeFiles(priorities);
 *
 * // Move storage to a different location
 * th.moveStorage("/path/to/new/location", new MoveFlags());
 * </pre>
 * <p>
 * <b>Performance Warnings:</b>
 * <b>⚠️ Synchronous Queries are Expensive:</b>
 * Any method that returns information (like , , etc.)
 * blocks the calling thread until the libtorrent background thread responds. This can be
 * expensive if called frequently or from GUI threads.
 * <p>
 * <b>Best Practices:</b>
 * <ul>
 *   <li>Call  once and extract multiple fields, don't call for each field</li>
 *   <li>Don't call status() in tight loops or frequently-called event handlers</li>
 *   <li>Cache results if you don't need the absolute latest values</li>
 *   <li>Use {@link SessionManager#postTorrentUpdates()} and STATE_UPDATE alerts for efficient polling</li>
 * </ul>
 * <p>
 * <b>Handle Validity:</b>
 * Once a torrent is removed from the session (via {@link SessionManager#remove(TorrentHandle)}),
 * its handle becomes invalid. Always check  before using a handle, especially
 * if you're storing handles for later use. Calling methods on an invalid handle will throw an exception.
 * <p>
 * <b>Thread Safety:</b>
 * The TorrentHandle itself is thread-safe, but the underlying torrent may be modified or removed
 * by the session at any time. Therefore, no guarantee is made about handle validity between calls.
 *
 * @see SessionManager - For starting/stopping torrents
 * @see TorrentStatus - For status information structure
 * @see Priority - For file download priorities
 *
 * @author gubatron
 * @author aldenml
 */
public final class TorrentHandle {

    private static final long REQUEST_STATUS_RESOLUTION_MILLIS = 500;
    // cache this zero flag for performance reasons
    private static final status_flags_t STATUS_FLAGS_ZERO = new status_flags_t();

    private final torrent_handle th;

    private long lastStatusRequestTime;
    private TorrentStatus lastStatus;

    /**
     * Wraps a native torrent handle. A handle does not own the torrent: it refers to it by identity and stops
     * being valid when the torrent is removed from the session.
     *
     * @param th the native object
     */
    public TorrentHandle(torrent_handle th) {
        this.th = th;
    }

    /**
     * Returns the native object this handle wraps.
     *
     * @return the native object
     */
    public torrent_handle swig() {
        return th;
    }

    /**
     * This flag has no effect (libtorrent upstream b43190ea7).
     * <p>
     * Blocks that have already been downloaded, or are being written or hash
     * checked, are never overwritten, since that would require synchronizing
     * with the disk subsystem. Only the missing blocks of a piece are written.
     * To replace data that failed the hash check, add the piece again once
     * {@link com.frostwire.jlibtorrent.alerts.HashFailedAlert} has been posted
     * for it.
     *
     * @deprecated libtorrent ignores it: {@link #addPiece(int, byte[], add_piece_flags_t)}
     * with this flag behaves like {@link #addPiece(int, byte[])}
     */
    @Deprecated(since = "2.1.3.4")
    public static final add_piece_flags_t OVERWRITE_EXISTING = torrent_handle.overwrite_existing;

    /**
     * This function will write {@code data} to the storage as piece {@code piece},
     * as if it had been downloaded from a peer. {@code data} is expected to
     * point to a buffer of as many bytes as the size of the specified piece.
     * The data in the buffer is copied and passed on to the disk IO thread
     * to be written at a later point.
     * <p>
     * Only the blocks of the piece that have not been downloaded yet are
     * written. Pieces we already have, and blocks already downloaded, are not
     * written to. {@link #OVERWRITE_EXISTING} no longer changes that: there is
     * currently no add_piece flag with an effect.
     * <p>
     * Since the data is written asynchronously, you may know that is passed
     * or failed the hash check by waiting for
     * {@link com.frostwire.jlibtorrent.alerts.PieceFinishedAlert} or
     * {@link com.frostwire.jlibtorrent.alerts.HashFailedAlert}.
     *
     * @param piece the piece index
     * @param data  the piece data
     * @param flags flags
     */
    public void addPiece(int piece, byte[] data, add_piece_flags_t flags) {
        byte_vector v = Vectors.bytes2byte_vector(data);
        try {
            th.add_piece_bytes(piece, v, flags);  // libtorrent copies the data
        } finally {
            v.delete();
        }
    }

    /**
     * Same as calling {@link #addPiece(int, byte[], add_piece_flags_t)} with
     * no flags.
     *
     * @param piece the piece index
     * @param data  the piece data
     */
    public void addPiece(int piece, byte[] data) {
        byte_vector v = Vectors.bytes2byte_vector(data);
        try {
            th.add_piece_bytes(piece, v);  // libtorrent copies the data
        } finally {
            v.delete();
        }
    }

    /**
     * This function starts an asynchronous read operation of the specified
     * piece from this torrent. You must have completed the download of the
     * specified piece before calling this function.
     * <p>
     * When the read operation is completed, it is passed back through an
     * alert, {@link com.frostwire.jlibtorrent.alerts.ReadPieceAlert}.
     * Since this alert is a response to an explicit
     * call, it will always be posted, regardless of the alert mask.
     * <p>
     * Note that if you read multiple pieces, the read operations are not
     * guaranteed to finish in the same order as you initiated them.
     *
     * @param piece the piece index
     */
    public void readPiece(int piece) {
        th.read_piece(piece);
    }

    /**
     * Returns true if this piece has been completely downloaded, and false
     * otherwise.
     *
     * @param piece the piece index
     * @return if piece has been completely downloaded
     */
    public boolean havePiece(int piece) {
        return th.have_piece(piece);
    }

    /**
     * Returns a list filled with one entry for each peer connected to this
     * torrent, given the handle is valid. If the handle is invalid, it will
     * return an empty list.
     * <p>
     * Each entry in the vector contains information about that particular peer.
     *
     * @return the list with the peers information
     * @see PeerInfo
     */
    public List<PeerInfo> peerInfo() {
        if (!th.is_valid()) {
            return new ArrayList<>();
        }

        peer_info_vector v = new peer_info_vector();
        th.get_peer_info(v);

        int size = (int) v.size();
        ArrayList<PeerInfo> l = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            l.add(new PeerInfo(v.get(i)));
        }

        return l;
    }

    /**
     * Returns the torrent's metadata: name, files, piece hashes. This is cheap, a shared
     * reference to the session's own object rather than a copy, so use it for reading. It keeps
     * the metadata alive even after the torrent is removed from the session or the session stops,
     * as long as you hold it.
     * <p>
     * Two limits:
     * <ul>
     *   <li>Since libtorrent 2.1 it is the info dictionary only: no trackers (see
     *   {@link #trackers()}), web seeds ({@link #urlSeeds()}), comment or creator.</li>
     *   <li>It has no v2 piece layers. To write the
     *   torrent back out as a .torrent file, use {@link #torrentFileWithHashes()}, or
     *   {@link TorrentInfo#bencode()} throws for v2 torrents.</li>
     * </ul>
     * <pre>{@code
     * TorrentInfo ti = handle.torrentFile();
     * if (ti != null) {
     *     System.out.println(ti.name() + ": " + ti.numFiles() + " files, " + ti.totalSize() + " bytes");
     * }
     * }</pre>
     *
     * @return the metadata, or {@code null} if the handle is invalid or the torrent has no metadata
     *         yet (a magnet link still fetching it)
     */
    public TorrentInfo torrentFile() {
        if (!th.is_valid()) {
            return null;
        }
        if (th.getClass() == torrent_handle.class) {
            torrent_info_ref ref = th.torrent_file_ref();
            return ref != null ? new TorrentInfo(ref) : null;
        }
        // Test subclasses of torrent_handle may override torrent_file_ptr() with a null or empty
        // native pointer; fall back so they never dereference it via JNI.
        torrent_info ti = th.torrent_file_ptr();
        return ti != null ? new TorrentInfo(ti) : null;
    }

    /**
     * Returns a copy of the torrent's metadata that includes the v2 piece layers, which
     * {@link #torrentFile()} leaves out. Use it to save a torrent from a running session, e.g. to
     * restore it on the next start: for a v2-only torrent this is the only object
     * {@link TorrentInfo#bencode()} can write.
     * <pre>{@code
     * TorrentInfo ti = handle.torrentFileWithHashes();
     * if (ti != null) {
     *     Files.write(Paths.get(ti.name() + ".torrent"), ti.bencode());
     * }
     * }</pre>
     * The piece layers are only present once libtorrent has them: when the torrent was added from
     * a .torrent file that carries them, or once it is seeding. For a v2 magnet download still in
     * progress, {@code bencode()} can still throw {@link IllegalStateException}; save it again later.
     * <p>
     * This makes a full copy, so it costs more than {@code torrentFile()}; don't call it on every
     * status update. libtorrent 2.1 removed {@code torrent_handle::torrent_file_with_hashes()}:
     * jlibtorrent builds the same .torrent from the handle's info dictionary, piece layers
     * ({@code piece_layers()}, a blocking call), trackers and web seeds. The comment, creator and
     * creation date of the original .torrent file aren't in the session, so they're missing.
     *
     * @return a copy of the metadata with piece layers, or {@code null} if the handle is invalid or
     *         the torrent has no metadata yet
     */
    public TorrentInfo torrentFileWithHashes() {
        if (!th.is_valid()) {
            return null;
        }
        error_code ec = new error_code();
        try {
            add_torrent_params p = th.torrent_file_with_hashes_atp(ec);
            return ec.value() == 0 && p.ti_ptr() != null ? new TorrentInfo(p) : null;
        } finally {
            ec.delete();
        }
    }

    /**
     * `status()`` will return a structure with information about the status
     * of this torrent. If the torrent_handle is invalid, it will throw
     * libtorrent_exception exception. See torrent_status. The ``flags``
     * argument filters what information is returned in the torrent_status.
     * Some information in there is relatively expensive to calculate, and if
     * you're not interested in it (and see performance issues), you can
     * filter them out.
     * <p>
     * This overload queries with no flags and caches the result for 500
     * milliseconds unless {@code force} is true. Because no flag is set, the
     * fields that are expensive to compute are <b>not</b> filled in:
     * {@link TorrentStatus#name()} is an empty string, and
     * {@link TorrentStatus#pieces()} and {@link TorrentStatus#verifiedPieces()}
     * are empty, unless you use {@link #status(status_flags_t)} with
     * {@link #QUERY_NAME}, {@link #QUERY_PIECES} or {@link #QUERY_VERIFIED_PIECES}
     * (and the other {@code QUERY_*} flags for their fields).
     * <p>
     * It is important not to call this method for each field in the status
     * for performance reasons.
     *
     * @param force skip the 500 milliseconds cache
     * @return the status, with only the cheap fields filled in
     */
    public TorrentStatus status(boolean force) {
        long now = System.currentTimeMillis();
        if (force || (now - lastStatusRequestTime) >= REQUEST_STATUS_RESOLUTION_MILLIS) {
            lastStatusRequestTime = now;
            lastStatus = new TorrentStatus(th.status(STATUS_FLAGS_ZERO));
        }

        return lastStatus;
    }

    /**
     * Returns a structure with information about the status
     * of this torrent. If the handle is invalid, it will throw
     * libtorrent_exception exception. See torrent_status. The ``flags``
     * argument filters what information is returned in the torrent_status.
     * Some information in there is relatively expensive to calculate, and if
     * you're not interested in it (and see performance issues), you can
     * filter them out.
     * <p>
     * Same as {@code status(false)}: queries with no flags, so
     * {@link TorrentStatus#name()}, {@link TorrentStatus#pieces()} and
     * {@link TorrentStatus#verifiedPieces()} are empty unless the result of
     * {@link #status(status_flags_t)} with the matching {@code QUERY_*} flag is used.
     *
     * @return the status, with only the cheap fields filled in
     */
    public TorrentStatus status() {
        return status(false);
    }

    /**
     * calculates ``distributed_copies``, ``distributed_full_copies`` and
     * ``distributed_fraction``.
     */
    public static final status_flags_t QUERY_DISTRIBUTED_COPIES = torrent_handle.query_distributed_copies;

    /**
     * includes partial downloaded blocks in ``total_done`` and
     * ``total_wanted_done``.
     */
    public static final status_flags_t QUERY_ACCURATE_DOWNLOAD_COUNTERS = torrent_handle.query_accurate_download_counters;

    /**
     * includes ``last_seen_complete``.
     */
    public static final status_flags_t QUERY_LAST_SEEN_COMPLETE = torrent_handle.query_last_seen_complete;

    /**
     * includes ``pieces``.
     */
    public static final status_flags_t QUERY_PIECES = torrent_handle.query_pieces;

    /**
     * includes ``verified_pieces`` (only applies to torrents in *seed mode*).
     */
    public static final status_flags_t QUERY_VERIFIED_PIECES = torrent_handle.query_verified_pieces;

    /**
     * includes ``torrent_file``, which is all the static information from the .torrent file.
     */
    public static final status_flags_t QUERY_TORRENT_FILE = torrent_handle.query_torrent_file;

    /**
     * includes {@code name}, the name of the torrent. This is either derived
     * from the .torrent file, or from the {@code &dn=} magnet link argument
     * or possibly some other source. If the name of the torrent is not
     * known, this is an empty string.
     */
    public static final status_flags_t QUERY_NAME = torrent_handle.query_name;

    /**
     * includes ``save_path``, the path to the directory the files of the
     * torrent are saved to.
     */
    public static final status_flags_t QUERY_SAVE_PATH = torrent_handle.query_save_path;

    /**
     * This method returns an up to date torrent status, the {@code flags} parameters
     * is an or-combination of the {@link status_flags_t} native values, in case you want
     * advanced (and expensive) fields filled. We recommend the use of the simple call
     * to  that internally keep a cache with a small time resolution.
     *
     * @param flags the flags
     * @return the status
     */
    public TorrentStatus status(status_flags_t flags) {
        return new TorrentStatus(th.status(flags));
    }

    /**
     * Returns an array (list) with information about pieces that are partially
     * downloaded or not downloaded at all but partially requested. See
     *  for the fields in the returned vector.
     *
     * @return a list with partial piece info
     */
    public ArrayList<PartialPieceInfo> getDownloadQueue() {
        partial_piece_info_vector v = new partial_piece_info_vector();
        th.get_download_queue(v);
        int size = (int) v.size();
        ArrayList<PartialPieceInfo> l = new ArrayList<>(size);

        for (int i = 0; i < size; i++) {
            l.add(new PartialPieceInfo(v.get(i)));
        }

        return l;
    }

    /**
     * Returns the info-hash for the torrent.
     * <p>
     * If this handle is to a torrent that hasn't loaded yet (for instance by being added)
     * by a URL, the returned value is undefined.
     *
     * @return the torrent info hash
     */
    public Sha1Hash infoHash() {
        return new Sha1Hash(th.info_hash());
    }

    /**
     * Note that this is a blocking function, unlike torrent_handle::is_valid() which returns immediately.
     *
     * @return Returns true if the torrent is in the session. It returns true before SessionHandle::removeTorrent() is called, and false afterward.
     */
    public boolean inSession() {
        return th.in_session();
    }

    /**
     * This method will disconnect all peers.
     * <p>
     * When a torrent is paused, it will however
     * remember all share ratios to all peers and remember all potential (not
     * connected) peers. Torrents may be paused automatically if there is a
     * file error (e.g. disk full) or something similar. See
     * {@link com.frostwire.jlibtorrent.alerts.FileErrorAlert}.
     * <p>
     * To know if a torrent is paused or not, call
     *  and inspect TorrentStatus#isPaused() .
     * <p>
     * The ``flags`` argument to pause can be set to
     * ``torrent_handle::graceful_pause`` which will delay the disconnect of
     * peers that we're still downloading outstanding requests from. The
     * torrent will not accept any more requests and will disconnect all idle
     * peers. As soon as a peer is done transferring the blocks that were
     * requested from it, it is disconnected. This is a graceful shut down of
     * the torrent in the sense that no downloaded bytes are wasted.
     * <p>
     * torrents that are auto-managed may be automatically resumed again. It
     * does not make sense to pause an auto-managed torrent without making it
     * not automanaged first.
     */
    public void pause() {
        th.pause();
    }

    /**
     * Will reconnect all peers.
     * <p>
     * Torrents that are auto-managed may be automatically resumed again.
     */
    public void resume() {
        th.resume();
    }

    /**
     * Returns the torrent's state flags (paused, auto-managed, sequential download, ...), see {@link TorrentFlags}.
     *
     * @return the current flags
     */
    public torrent_flags_t flags() {
        return th.flags();
    }

    /**
     * Sets the flags selected by {@code mask} to the values they have in {@code flags}, which allows setting and
     * clearing flags in one call. Flags outside the mask are left unchanged.
     * <p>
     * The {@code seed_mode} flag is special: once the torrent has been added it can only be cleared, and it can only
     * be set through {@link AddTorrentParams} when adding the torrent.
     *
     * @param flags the new values of the flags in the mask
     * @param mask the flags to change, see {@link TorrentFlags}
     */
    public void setFlags(torrent_flags_t flags, torrent_flags_t mask) {
        th.set_flags(flags, mask);
    }

    /**
     * Sets the given flags and leaves every other flag unchanged. See {@link #setFlags(torrent_flags_t, torrent_flags_t)}
     * for the special case of the {@code seed_mode} flag.
     *
     * @param flags the flags to set, see {@link TorrentFlags}
     */
    public void setFlags(torrent_flags_t flags) {
        th.set_flags(flags);
    }

    /**
     * Clears the given flags and leaves every other flag unchanged.
     *
     * @param flags the flags to clear, see {@link TorrentFlags}
     */
    public void unsetFlags(torrent_flags_t flags) {
        th.unset_flags(flags);
    }

    /**
     * Instructs libtorrent to flush all the disk caches for this torrent and
     * close all file handles. This is done asynchronously and you will be
     * notified that it's complete through {@link com.frostwire.jlibtorrent.alerts.CacheFlushedAlert}.
     * <p>
     * Note that by the time you get the alert, libtorrent may have cached
     * more data for the torrent, but you are guaranteed that whatever cached
     * data libtorrent had by the time you called
     * {@code flushCache()} has been written to disk.
     */
    public void flushCache() {
        th.flush_cache();
    }

    /**
     * Returns true if any whole chunk has been downloaded
     * since the torrent was first loaded or since the last time the resume
     * data was saved. When saving resume data periodically, it makes sense
     * to skip any torrent which hasn't downloaded anything since the last
     * time.
     * <p>
     * A torrent's resume data is considered saved as soon as the alert is
     * posted. It is important to make sure this alert is received and
     * handled in order for this function to be meaningful.
     *
     * @return true if data has been downloaded since the last time the resume
     * data was saved.
     */
    public boolean needSaveResumeData() {
        return th.need_save_resume_data();
    }

    /**
     * Every torrent that is added is assigned a queue position exactly one
     * greater than the greatest queue position of all existing torrents.
     * Torrents that are being seeded have -1 as their queue position, since
     * they're no longer in line to be downloaded.
     * <p>
     * When a torrent is removed or turns into a seed, all torrents with
     * greater queue positions have their positions decreased to fill in the
     * space in the sequence.
     * <p>
     * This function returns the torrent's position in the download
     * queue. The torrents with the smallest numbers are the ones that are
     * being downloaded. The smaller number, the closer the torrent is to the
     * front of the line to be started.
     * <p>
     * The queue position is also available in the torrent_status.
     *
     * @return the queue position, counted from 0 at the front of the line; -1 for a seeding torrent, which is no longer in the queue
     */
    public int queuePosition() {
        return th.queue_position2();
    }

    /**
     * The {@code queue_position_*()} functions adjust the torrents position in
     * the queue. Up means closer to the front and down means closer to the
     * back of the queue. Top and bottom refers to the front and the back of
     * the queue respectively.
     */
    public void queuePositionUp() {
        th.queue_position_up();
    }

    /**
     * The {@code queue_position_*()} functions adjust the torrents position in
     * the queue. Up means closer to the front and down means closer to the
     * back of the queue. Top and bottom refers to the front and the back of
     * the queue respectively.
     */
    public void queuePositionDown() {
        th.queue_position_down();
    }

    /**
     * The {@code queue_position_*()} functions adjust the torrents position in
     * the queue. Up means closer to the front and down means closer to the
     * back of the queue. Top and bottom refers to the front and the back of
     * the queue respectively.
     */
    public void queuePositionTop() {
        th.queue_position_top();
    }

    /**
     * The {@code queue_position_*()} functions adjust the torrents position in
     * the queue. Up means closer to the front and down means closer to the
     * back of the queue. Top and bottom refers to the front and the back of
     * the queue respectively.
     */
    public void queuePositionBottom() {
        th.queue_position_bottom();
    }

    /**
     * Updates the position in the queue for this torrent. The relative order
     * of all other torrents remain intact but their numerical queue position
     * shifts to make space for this torrent's new position
     *
     * @param position the new position
     */
    public void queuePositionSet(int position) {
        th.queue_position_set2(position);
    }

    /**
     * For SSL torrents, use this to specify a path to a .pem file to use as
     * this client's certificate. The certificate must be signed by the
     * certificate in the .torrent file to be valid.
     * <p>
     * Note that when a torrent first starts up, and it needs a certificate,
     * it will suspend connecting to any peers until it has one. It's
     * typically desirable to resume the torrent after setting the SSL
     * certificate.
     * <p>
     * If you receive a {@link com.frostwire.jlibtorrent.alerts.TorrentNeedCertAlert},
     * you need to call this to provide a valid cert. If you don't have a cert
     * you won't be allowed to connect to any peers.
     *
     * @param certificate is a path to the (signed) certificate in .pem format
     *                    corresponding to this torrent.
     * @param privateKey  is a path to the private key for the specified
     *                    certificate. This must be in .pem format.
     * @param dhParams    is a path to the Diffie-Hellman parameter file, which
     *                    needs to be in .pem format. You can generate this file using the
     *                    openssl command like this: ``openssl dhparam -outform PEM -out
     *                    dhparams.pem 512``.
     */
    public void setSslCertificate(String certificate, String privateKey, String dhParams) {
        th.set_ssl_certificate(certificate, privateKey, dhParams);
    }

    /**
     * For SSL torrents, use this to specify a path to a .pem file to use as
     * this client's certificate. The certificate must be signed by the
     * certificate in the .torrent file to be valid.
     * <p>
     * Note that when a torrent first starts up, and it needs a certificate,
     * it will suspend connecting to any peers until it has one. It's
     * typically desirable to resume the torrent after setting the SSL
     * certificate.
     * <p>
     * If you receive a {@link com.frostwire.jlibtorrent.alerts.TorrentNeedCertAlert},
     * you need to call this to provide a valid cert. If you don't have a cert
     * you won't be allowed to connect to any peers.
     *
     * @param certificate is a path to the (signed) certificate in .pem format
     *                    corresponding to this torrent.
     * @param privateKey  is a path to the private key for the specified
     *                    certificate. This must be in .pem format.
     * @param dhParams    is a path to the Diffie-Hellman parameter file, which
     *                    needs to be in .pem format. You can generate this file using the
     *                    openssl command like this: ``openssl dhparam -outform PEM -out
     *                    dhparams.pem 512``.
     * @param passphrase  may be specified if the private key is encrypted and
     *                    requires a passphrase to be decrypted.
     */
    public void setSslCertificate(String certificate, String privateKey, String dhParams, String passphrase) {
        th.set_ssl_certificate(certificate, privateKey, dhParams, passphrase);
    }

    /**
     * This method is like  but takes the actual
     * certificate, private key and DH params as byte arrays, rather than paths
     * to files.
     *
     * @param certificate buffer of the (signed) certificate in .pem format
     *                    corresponding to this torrent.
     * @param privateKey  buffer of the private key for the specified
     *                    certificate. This must be in .pem format.
     * @param dhParams    buffer of the Diffie-Hellman parameter file, which
     *                    needs to be in .pem format.
     */
    void setSslCertificateBuffer(byte[] certificate, byte[] privateKey, byte[] dhParams) {
        byte_vector cert = Vectors.bytes2byte_vector(certificate);
        byte_vector pk = Vectors.bytes2byte_vector(privateKey);
        byte_vector dh = Vectors.bytes2byte_vector(dhParams);
        try {
            th.set_ssl_certificate_buffer2(cert, pk, dh);  // copied into strings
        } finally {
            cert.delete();
            pk.delete();
            dh.delete();
        }
    }

    /**
     * The disk cache will be flushed before creating the resume data.
     * This avoids a problem with file timestamps in the resume data in
     * case the cache hasn't been flushed yet.
     */
    public static final resume_data_flags_t FLUSH_DISK_CACHE = torrent_handle.flush_disk_cache;

    /**
     * The resume data will contain the metadata from the torrent file as
     * well. This is default for any torrent that's added without a
     * torrent file (such as a magnet link or a URL).
     */
    public static final resume_data_flags_t SAVE_INFO_DICT = torrent_handle.save_info_dict;

    /**
     * If nothing significant has changed in the torrent since the last
     * time resume data was saved, fail this attempt. Significant changes
     * primarily include more data having been downloaded, file or piece
     * priorities having changed etc. If the resume data doesn't need
     * saving, a save_resume_data_failed_alert is posted with the error
     * resume_data_not_modified.
     */
    public static final resume_data_flags_t ONLY_IF_MODIFIED = torrent_handle.only_if_modified;

    /**
     * ``save_resume_data()`` generates fast-resume data and returns it as an
     * entry. This entry is suitable for being bencoded. For more information
     * about how fast-resume works, see fast-resume_.
     * <p>
     * The ``flags`` argument is a bitmask of flags ORed together. see
     * save_resume_flags_t
     * <p>
     * This operation is asynchronous, ``save_resume_data`` will return
     * immediately. The resume data is delivered when it's done through an
     * save_resume_data_alert.
     * <p>
     * The fast resume data will be empty in the following cases:
     * <p>
     * 1. The torrent handle is invalid.
     * 2. The torrent is checking (or is queued for checking) its storage, it
     * will obviously not be ready to write resume data.
     * 3. The torrent hasn't received valid metadata and was started without
     * metadata (see libtorrent's metadata-from-peers_ extension)
     * <p>
     * Note that by the time you receive the fast resume data, it may already
     * be invalid if the torrent is still downloading! The recommended
     * practice is to first pause the session, then generate the fast resume
     * data, and then close it down. Make sure to not remove_torrent() before
     * you receive the save_resume_data_alert though. There's no need to
     * pause when saving intermittent resume data.
     * <p>
     * .. warning::
     * If you pause every torrent individually instead of pausing the
     * session, every torrent will have its paused state saved in the
     * resume data!
     * <p>
     * .. warning::
     * The resume data contains the modification timestamps for all files.
     * If one file has been modified when the torrent is added again, the
     * will be rechecked. When shutting down, make sure to flush the disk
     * cache before saving the resume data. This will make sure that the
     * file timestamps are up to date and won't be modified after saving
     * the resume data. The recommended way to do this is to pause the
     * torrent, which will flush the cache and disconnect all peers.
     * <p>
     * .. note::
     * It is typically a good idea to save resume data whenever a torrent
     * is completed or paused. In those cases you don't need to pause the
     * torrent or the session, since the torrent will do no more writing to
     * its files. If you save resume data for torrents when they are
     * paused, you can accelerate the shutdown process by not saving resume
     * data again for paused torrents. Completed torrents should have their
     * resume data saved when they complete and on exit, since their
     * statistics might be updated.
     * <p>
     * In full allocation mode the reume data is never invalidated by
     * subsequent writes to the files, since pieces won't move around. This
     * means that you don't need to pause before writing resume data in full
     * or sparse mode. If you don't, however, any data written to disk after
     * you saved resume data and before the session closed is lost.
     * <p>
     * It also means that if the resume data is out dated, libtorrent will
     * not re-check the files, but assume that it is fairly recent. The
     * assumption is that it's better to loose a little bit than to re-check
     * the entire file.
     * <p>
     * It is still a good idea to save resume data periodically during
     * download as well as when closing down.
     * <p>
     * Example code to pause and save resume data for all torrents and wait
     * for the alerts:
     * <p>
     * .. code:: c++
     * <pre>
     * {@code
     * extern int outstanding_resume_data; // global counter of outstanding resume data
     * std::vector<torrent_handle> handles = ses.get_torrents();
     * ses.pause();
     * for (std::vector<torrent_handle>::iterator i = handles.begin();
     * i != handles.end(); ++i)
     * {
     * torrent_handle& h = *i;
     * if (!h.is_valid()) continue;
     * torrent_status s = h.status();
     * if (!s.has_metadata) continue;
     * if (!s.need_save_resume_data()) continue;
     *
     * h.save_resume_data();
     * ++outstanding_resume_data;
     * }
     *
     * while (outstanding_resume_data > 0)
     * {
     * alert const* a = ses.wait_for_alert(seconds(10));
     *
     * // if we don't get an alert within 10 seconds, abort
     * if (a == 0) break;
     *
     * std::auto_ptr<alert> holder = ses.pop_alert();
     *
     * if (alert_cast<save_resume_data_failed_alert>(a))
     * {
     * process_alert(a);
     * --outstanding_resume_data;
     * continue;
     * }
     *
     * save_resume_data_alert const* rd = alert_cast<save_resume_data_alert>(a);
     * if (rd == 0)
     * {
     * process_alert(a);
     * continue;
     * }
     *
     * torrent_handle h = rd->handle;
     * torrent_status st = h.status(torrent_handle::query_save_path | torrent_handle::query_name);
     * std::ofstream out((st.save_path
     * + "/" + st.name + ".fastresume").c_str()
     * , std::ios_base::binary);
     * out.unsetf(std::ios_base::skipws);
     * bencode(std::ostream_iterator<char>(out), *rd->resume_data);
     * --outstanding_resume_data;
     * }
     * }
     * </pre>
     * .. note::
     * Note how ``outstanding_resume_data`` is a global counter in this
     * example. This is deliberate, otherwise there is a race condition for
     * torrents that was just asked to save their resume data, they posted
     * the alert, but it has not been received yet. Those torrents would
     * report that they don't need to save resume data again, and skipped by
     * the initial loop, and thwart the counter otherwise.
     */
    public void saveResumeData(resume_data_flags_t flags) {
        th.save_resume_data(flags);
    }

    /**
     * Similar to calling  with
     * empty flags.
     */
    public void saveResumeData() {
        th.save_resume_data();
    }

    /**
     * Returns true if this handle refers to a valid torrent and false if it
     * hasn't been initialized or if the torrent it refers to has been
     * aborted. Note that a handle may become invalid after it has been added
     * to the session. Usually this is because the storage for the torrent is
     * somehow invalid or if the filenames are not allowed (and hence cannot
     * be opened/created) on your filesystem. If such an error occurs, a
     * file_error_alert is generated and all handles that refers to that
     * torrent will become invalid.
     *
     * @return true if this handle refers to a valid torrent and false if it hasn't been initialized or if the torrent it refers to has been aborted
     */
    public boolean isValid() {
        return th.is_valid();
    }

    /**
     * Asks libtorrent 2.1 for the files the torrent has open. The answer comes back as a
     * {@link com.frostwire.jlibtorrent.alerts.FileStatusAlert}, without blocking this thread.
     */
    public void postFileStatus() {
        th.post_file_status();
    }

    /**
     * Asks libtorrent 2.1 for the priority of every file. The answer comes back as a
     * {@link com.frostwire.jlibtorrent.alerts.FilePrioritiesAlert}, without blocking this thread
     * the way {@link #filePriorities()} does.
     */
    public void postFilePriorities() {
        th.post_file_priorities();
    }

    /**
     * Generates a magnet URI from the specified torrent. If the torrent
     * handle is invalid, null is returned.
     *
     * @return the magnet URI, or {@code null} if the torrent handle is invalid
     */
    public String makeMagnetUri() {
        return th.is_valid() ? th.make_magnet_uri() : null;
    }

    /**
     * Returns this torrent's upload rate limit.
     *
     * @return the limit in bytes per second, or {@code -1} when the torrent has no limit of its own
     * @see #setUploadLimit(int)
     */
    public int getUploadLimit() {
        return th.upload_limit();
    }

    /**
     * Limits the upload bandwidth used by this torrent.
     * <p>
     * A value of zero or less removes the limit. Setting a limit higher than the session-wide upload rate limit
     * ({@link SettingsPack#uploadRateLimit(int)}) does not override it: a torrent can never upload more than the global
     * limit. Local peers are not rate limited by default.
     *
     * @param limit the limit in bytes per second
     * @see #getUploadLimit()
     */
    public void setUploadLimit(int limit) {
        th.set_upload_limit(limit);
    }

    /**
     * Returns this torrent's download rate limit.
     *
     * @return the limit in bytes per second, or {@code -1} when the torrent has no limit of its own
     * @see #setDownloadLimit(int)
     */
    public int getDownloadLimit() {
        return th.download_limit();
    }

    /**
     * Limits the download bandwidth used by this torrent.
     * <p>
     * A value of zero or less removes the limit. Setting a limit higher than the session-wide download rate limit
     * ({@link SettingsPack#downloadRateLimit(int)}) does not override it: a torrent can never download more than the global
     * limit. Local peers are not rate limited by default.
     *
     * @param limit the limit in bytes per second
     * @see #getDownloadLimit()
     */
    public void setDownloadLimit(int limit) {
        th.set_download_limit(limit);
    }

    /**
     * This method puts the torrent back in a state where it assumes to
     * have no resume data. All peers will be disconnected and the torrent
     * will stop announcing to the tracker. The torrent will be added to the
     * checking queue, and will be checked (all the files will be read and
     * compared to the piece hashes). Once the check is complete, the torrent
     * will start connecting to peers again, as normal.
     */
    public void forceRecheck() {
        th.force_recheck();
    }

    /**
     * By default, force-reannounce will still honor the min-interval
     * published by the tracker. If this flag is set, it will be ignored
     * and the tracker is announced immediately.
     * <p>
     * <b>Example:</b>
     * <pre>{@code
     * TorrentHandle th = ...;
     *
     * // Force immediate reannounce, ignoring tracker min-interval
     * th.forceReannounce(0, -1, TorrentHandle.IGNORE_MIN_INTERVAL);
     * }</pre>
     *
     * @see #forceReannounce(int, int, reannounce_flags_t)
     * @see #HIGH_PRIORITY
     */
    public static final reannounce_flags_t IGNORE_MIN_INTERVAL = torrent_handle.ignore_min_interval;

    /**
     * When set, the reannounce is given high priority, placing it at the front
     * of the tracker announce queue. This is useful when you want the announce
     * to happen as soon as possible, for example when a torrent finishes
     * downloading and you want to quickly notify the tracker you are now seeding.
     * <p>
     * Can be combined with {@link #IGNORE_MIN_INTERVAL} using
     * {@code or_()} for the most aggressive reannouncement behavior.
     * <p>
     * <b>Example:</b>
     * <pre>{@code
     * TorrentHandle th = ...;
     *
     * // High-priority reannounce to all trackers
     * th.forceReannounce(0, -1, TorrentHandle.HIGH_PRIORITY);
     *
     * // Combine flags: ignore min-interval AND high priority
     * reannounce_flags_t flags = TorrentHandle.IGNORE_MIN_INTERVAL
     *     .or_(TorrentHandle.HIGH_PRIORITY);
     * th.forceReannounce(0, -1, flags);
     *
     * // High-priority reannounce to a specific tracker (index 0)
     * th.forceReannounce(0, 0, TorrentHandle.HIGH_PRIORITY);
     * }</pre>
     *
     * @see #forceReannounce(int, int, reannounce_flags_t)
     * @see #IGNORE_MIN_INTERVAL
     */
    public static final reannounce_flags_t HIGH_PRIORITY = torrent_handle.high_priority;

    /**
     * Forces this torrent to do another tracker request, to receive new peers.
     * <p>
     * If the tracker's {@code min_interval} has not passed since the last
     * announce, the forced announce will be scheduled to happen immediately
     * as the {@code min_interval} expires. This is to honor trackers' minimum
     * re-announce interval settings. Use {@link #IGNORE_MIN_INTERVAL} to
     * bypass this behavior.
     * <p>
     * <b>Example:</b>
     * <pre>{@code
     * TorrentHandle th = ...;
     *
     * // Reannounce in 30 seconds, to tracker at index 0, with high priority
     * th.forceReannounce(30, 0, TorrentHandle.HIGH_PRIORITY);
     *
     * // Immediate reannounce to all trackers, ignoring min-interval
     * reannounce_flags_t flags = TorrentHandle.IGNORE_MIN_INTERVAL
     *     .or_(TorrentHandle.HIGH_PRIORITY);
     * th.forceReannounce(0, -1, flags);
     * }</pre>
     *
     * @param seconds       number of seconds from now to issue the tracker announces
     * @param tracker_index index of the tracker to re-announce to, or -1 for all trackers
     * @param flags         reannounce flags (e.g. {@link #IGNORE_MIN_INTERVAL},
     *                      {@link #HIGH_PRIORITY})
     * @see #IGNORE_MIN_INTERVAL
     * @see #HIGH_PRIORITY
     */
    public void forceReannounce(int seconds, int tracker_index, reannounce_flags_t flags) {
        th.force_reannounce(seconds, tracker_index, flags);
    }

    /**
     * Forces this torrent to do another tracker request, to receive new peers.
     * <p>
     * If the tracker's {@code min_interval} has not passed since the last
     * announce, the forced announce will be scheduled to happen immediately
     * as the {@code min_interval} expires.
     * <p>
     * <b>Example:</b>
     * <pre>{@code
     * TorrentHandle th = ...;
     *
     * // Reannounce in 60 seconds, to tracker at index 2
     * th.forceReannounce(60, 2);
     *
     * // Reannounce immediately to all trackers
     * th.forceReannounce(0, -1);
     * }</pre>
     *
     * @param seconds       number of seconds from now to issue the tracker announces
     * @param tracker_index index of the tracker to re-announce to, or -1 for all trackers
     * @see #forceReannounce(int, int, reannounce_flags_t)
     */
    public void forceReannounce(int seconds, int tracker_index) {
        th.force_reannounce(seconds, tracker_index);
    }

    /**
     * Forces this torrent to do another tracker request to all trackers,
     * to receive new peers.
     * <p>
     * If the tracker's {@code min_interval} has not passed since the last
     * announce, the forced announce will be scheduled to happen immediately
     * as the {@code min_interval} expires.
     * <p>
     * <b>Example:</b>
     * <pre>{@code
     * TorrentHandle th = ...;
     *
     * // Reannounce to all trackers in 30 seconds
     * th.forceReannounce(30);
     * }</pre>
     *
     * @param seconds number of seconds from now to issue the tracker announces
     * @see #forceReannounce(int, int, reannounce_flags_t)
     */
    public void forceReannounce(int seconds) {
        th.force_reannounce(seconds);
    }

    /**
     * Forces this torrent to immediately do another tracker request to all
     * trackers, to receive new peers.
     * <p>
     * If the tracker's {@code min_interval} has not passed since the last
     * announce, the forced announce will be scheduled to happen immediately
     * as the {@code min_interval} expires. This is to honor trackers' minimum
     * re-announce interval settings.
     * <p>
     * <b>Example:</b>
     * <pre>{@code
     * TorrentHandle th = ...;
     *
     * // Simple immediate reannounce
     * th.forceReannounce();
     *
     * // For more control, use the overloaded versions with flags:
     * th.forceReannounce(0, -1, TorrentHandle.IGNORE_MIN_INTERVAL);
     * }</pre>
     *
     * @see #forceReannounce(int, int, reannounce_flags_t)
     * @see #IGNORE_MIN_INTERVAL
     * @see #HIGH_PRIORITY
     */
    public void forceReannounce() {
        th.force_reannounce();
    }

    /**
     * Announce the torrent to the DHT immediately.
     */
    public void forceDHTAnnounce() {
        th.force_dht_announce();
    }

    /**
     * Will return a sorted list with the trackers of this torrent.
     * <p>
     * The announce entry contains both a string {@code url} which specify the
     * announce url for the tracker as well as an int {@code tier}, which
     * specifies the order in which this tracker is tried.
     *
     * @return the list of trackers
     */
    public List<AnnounceEntry> trackers() {
        if (!th.is_valid()) {
            return Collections.emptyList();
        }
        return TorrentInfo.trackers(th.trackers());
    }

    /**
     * Will send a scrape request to the tracker. A
     * scrape request queries the tracker for statistics such as total number
     * of incomplete peers, complete peers, number of downloads etc.
     * <p>
     * This request will specifically update the ``num_complete`` and
     * ``num_incomplete`` fields in the torrent_status struct once it
     * completes. When it completes, it will generate a scrape_reply_alert.
     * If it fails, it will generate a scrape_failed_alert.
     */
    public void scrapeTracker() {
        th.scrape_tracker();
    }

    /**
     * If you want libtorrent to use another list of trackers for this torrent,
     * you can use  which takes a list of the same
     * form as the one returned from  and will replace it.
     * If you want an immediate effect, you have to call .
     * <p>
     * The updated set of trackers will be saved in the resume data, and when
     * a torrent is started with resume data, the trackers from the resume
     * data will replace the original ones.
     *
     * @param trackers the list of trackers
     * @see AnnounceEntry
     */
    public void replaceTrackers(List<AnnounceEntry> trackers) {
        announce_entry_vector v = new announce_entry_vector();

        for (AnnounceEntry t : trackers) {
            v.add(t.swig());
        }

        th.replace_trackers(v);
    }

    /**
     * This method will look if the specified tracker is already in the
     * set. If it is, it doesn't do anything. If it's not in the current set
     * of trackers, it will insert it in the tier specified in the
     * .
     * <p>
     * The updated set of trackers will be saved in the resume data, and when
     * a torrent is started with resume data, the trackers from the resume
     * data will replace the original ones.
     */
    public void addTracker(AnnounceEntry tracker) {
        th.add_tracker(tracker.swig());
    }

    /**
     * Adds a URL to the torrent's list of web seeds (BEP 19). If the URL is already in the list the call has no
     * effect. The torrent connects to the server and downloads pieces from it unless the torrent is paused, queued,
     * checking or seeding.
     *
     * @param url the URL of the web seed
     * @see #removeUrlSeed(String)
     * @see #urlSeeds()
     */
    public void addUrlSeed(String url) {
        th.add_url_seed(url);
    }

    /**
     * Removes a URL from the torrent's list of web seeds, if it is in the list.
     *
     * @param url the URL of the web seed
     * @see #addUrlSeed(String)
     */
    public void removeUrlSeed(String url) {
        th.remove_url_seed(url);
    }

    /**
     * Return a set of the url seeds currently in this
     * torrent. This list is based on BEP 19.
     *
     * @return the url seed list
     */
    public List<String> urlSeeds() {
        return Vectors.string_vector2list(th.get_url_seeds());
    }

    /**
     * Returns an array with the availability for each piece in this torrent.
     * libtorrent does not keep track of availability for seeds, so if the
     * torrent is seeding the availability for all pieces is reported as 0.
     * <p>
     * The piece availability is the number of peers that we are connected
     * that has advertised having a particular piece. This is the information
     * that libtorrent uses in order to prefer picking rare pieces.
     *
     * @return the array with piece availability
     */
    public int[] pieceAvailability() {
        int_vector v = new int_vector();
        th.piece_availability(v);
        return Vectors.int_vector2ints(v);
    }

    // These functions are used to set and get the priority of individual
    // pieces. By default all pieces have priority 1. That means that the
    // random rarest first algorithm is effectively active for all pieces.
    // You may however change the priority of individual pieces. There are 8
    // different priority levels:
    //
    //  0. piece is not downloaded at all
    //  1. normal priority. Download order is dependent on availability
    //  2. higher than normal priority. Pieces are preferred over pieces with
    //     the same availability, but not over pieces with lower availability
    //  3. pieces are as likely to be picked as partial pieces.
    //  4. pieces are preferred over partial pieces, but not over pieces with
    //     lower availability
    //  5. *currently the same as 4*
    //  6. piece is as likely to be picked as any piece with availability 1
    //  7. maximum priority, availability is disregarded, the piece is
    //     preferred over any other piece with lower priority
    //
    // The exact definitions of these priorities are implementation details,
    // and subject to change. The interface guarantees that higher number
    // means higher priority, and that 0 means do not download.
    //
    // ``piece_priority`` sets or gets the priority for an individual piece,
    // specified by ``index``.
    //
    // ``prioritize_pieces`` takes a vector of integers, one integer per
    // piece in the torrent. All the piece priorities will be updated with
    // the priorities in the vector.
    //
    // ``piece_priorities`` returns a vector with one element for each piece
    // in the torrent. Each element is the current priority of that piece.

    /**
     * Sets the priority of the piece at {@code index}.
     * <p>
     * Eventually consistent: the change is posted to the network thread, so
     * reading it back right after this call with {@link #piecePriority(int)} or
     * {@link #piecePriorities()} can still return the previous value.
     * <p>
     * A torrent that has finished (a seed) has no piece picker, and the call is
     * ignored for it, as is the case for a torrent with no metadata.
     */
    public void piecePriority(int index, Priority priority) {
        th.piece_priority2(index, priority.swig());
    }

    /**
     * The priority of the piece at {@code index}. Eventually consistent: right
     * after {@link #piecePriority(int, Priority)} it can return the previous value.
     */
    public Priority piecePriority(int index) {
        return Priority.fromSwig(th.piece_priority2(index));
    }

    /**
     * Sets the priority of every piece. Eventually consistent and ignored on a
     * finished torrent, see {@link #piecePriority(int, Priority)}.
     */
    public void prioritizePieces(Priority[] priorities) {
        th.prioritize_pieces2(Priority.array2vector(priorities));
    }

    /**
     * The priority of every piece. Eventually consistent: right after a setter it
     * can return the previous values, see {@link #piecePriority(int, Priority)}.
     */
    public Priority[] piecePriorities() {
        int_vector v = th.get_piece_priorities2();
        int size = (int) v.size();
        Priority[] arr = new Priority[size];
        for (int i = 0; i < size; i++) {
            arr[i] = Priority.fromSwig(v.get(i));
        }
        return arr;
    }

    /**
     * index must be in the range [0, number_of_files).
     * <p>
     * The priority values are the same as for piece_priority().
     * <p>
     * Whenever a file priority is changed, all other piece priorities are
     * reset to match the file priorities. In order to maintain sepcial
     * priorities for particular pieces, piece_priority() has to be called
     * again for those pieces.
     * <p>
     * You cannot set the file priorities on a torrent that does not yet have
     * metadata or a torrent that is a seed. ``file_priority(int, int)`` and
     * prioritize_files() are both no-ops for such torrents.
     * <p>
     * Eventually consistent: the change is posted to the network thread, so
     * reading it back right after this call with {@link #filePriority(int)} or
     * {@link #filePriorities()} can still return the previous value.
     *
     * @param index the index, counted from 0
     * @param priority the priority
     */
    public void filePriority(int index, Priority priority) {
        th.file_priority2(index, priority.swig());
    }

    /**
     * index must be in the range [0, number_of_files).
     * <p>
     * queries or sets the priority of file index.
     * <p>
     * Eventually consistent: right after {@link #filePriority(int, Priority)} or
     * {@link #prioritizeFiles(Priority[])} it can return the previous value.
     *
     * @param index the index, counted from 0
     * @return the download priority of the file
     */
    public Priority filePriority(int index) {
        return Priority.fromSwig(th.file_priority2(index));
    }

    /**
     * Takes a vector that has at as many elements as
     * there are files in the torrent. Each entry is the priority of that
     * file. The function sets the priorities of all the pieces in the
     * torrent based on the vector.
     *
     * @param priorities the array of priorities
     */
    public void prioritizeFiles(Priority[] priorities) {
        th.prioritize_files2(Priority.array2vector(priorities));
    }

    /**
     * Returns a vector with the priorities of all files.
     * <p>
     * Eventually consistent: right after a setter it can return the previous
     * values, see {@link #filePriority(int, Priority)}.
     *
     * @return the array of priorities.
     */
    public Priority[] filePriorities() {
        int_vector v = th.get_file_priorities2();
        int size = (int) v.size();
        Priority[] arr = new Priority[size];
        for (int i = 0; i < size; i++) {
            arr[i] = Priority.fromSwig(v.get(i));
        }
        return arr;
    }

    /**
     * This function sets or resets the deadline associated with a specific
     * piece index (``index``). libtorrent will attempt to download this
     * entire piece before the deadline expires. This is not necessarily
     * possible, but pieces with a more recent deadline will always be
     * prioritized over pieces with a deadline further ahead in time. The
     * deadline (and flags) of a piece can be changed by calling this
     * function again.
     * <p>
     * If the piece is already downloaded when this call is made, nothing
     * happens, unless the alert_when_available flag is set, in which case it
     * will do the same thing as calling read_piece() for ``index``.
     *
     * @param index the index, counted from 0
     * @param deadline
     */
    public void setPieceDeadline(int index, int deadline) {
        th.set_piece_deadline(index, deadline);
    }

    /**
     * Flag for {@link #setPieceDeadline(int, int, deadline_flags_t)}: ask libtorrent to deliver the piece's data in a
     * {@code read_piece_alert} once the piece has been downloaded.
     */
    public static final deadline_flags_t ALERT_WHEN_AVAILABLE = torrent_handle.alert_when_available;

    /**
     * This function sets or resets the deadline associated with a specific
     * piece index (``index``). libtorrent will attempt to download this
     * entire piece before the deadline expires. This is not necessarily
     * possible, but pieces with a more recent deadline will always be
     * prioritized over pieces with a deadline further ahead in time. The
     * deadline (and flags) of a piece can be changed by calling this
     * function again.
     * <p>
     * The ``flags`` parameter can be used to ask libtorrent to send an alert
     * once the piece has been downloaded, by passing alert_when_available.
     * When set, the read_piece_alert alert will be delivered, with the piece
     * data, when it's downloaded.
     * <p>
     * If the piece is already downloaded when this call is made, nothing
     * happens, unless the alert_when_available flag is set, in which case it
     * will do the same thing as calling read_piece() for ``index``.
     *
     * @param index the index, counted from 0
     * @param deadline
     * @param flags the flags
     */
    public void setPieceDeadline(int index, int deadline, deadline_flags_t flags) {
        th.set_piece_deadline(index, deadline, flags);
    }

    /**
     * Removes the deadline from the piece. If it
     * hasn't already been downloaded, it will no longer be considered a
     * priority.
     *
     * @param index the index, counted from 0
     */
    public void resetPieceDeadline(int index) {
        th.reset_piece_deadline(index);
    }

    /**
     * Removes deadlines on all pieces in the torrent.
     * As if  was called on all pieces.
     */
    public void clearPieceDeadlines() {
        th.clear_piece_deadlines();
    }

    /**
     * Only calculate file progress at piece granularity. This makes
     * the `fileProgress()` call cheaper and also only takes bytes that
     * have passed the hash check into account, so progress cannot
     * regress in this mode.
     */
    public static final file_progress_flags_t PIECE_GRANULARITY = torrent_handle.piece_granularity;

    /**
     * This function fills in the supplied vector, or returns a vector, with
     * the number of bytes downloaded of each file in this torrent. The
     * progress values are ordered the same as the files in the
     * torrent_info.
     * <p>
     * This operation is not very cheap. Its complexity is *O(n + mj)*.
     * Where *n* is the number of files, *m* is the number of currently
     * downloading pieces and *j* is the number of blocks in a piece.
     * <p>
     * The ``flags`` parameter can be used to specify the granularity of the
     * file progress. If left at the default value of 0, the progress will be
     * as accurate as possible, but also more expensive to calculate. If
     * ``torrent_handle::piece_granularity`` is specified, the progress will
     * be specified in piece granularity. i.e. only pieces that have been
     * fully downloaded and passed the hash check count. When specifying
     * piece granularity, the operation is a lot cheaper, since libtorrent
     * already keeps track of this internally and no calculation is required.
     */
    public long[] fileProgress(file_progress_flags_t flags) {
        int64_vector v = new int64_vector();
        th.file_progress(v, flags);
        return Vectors.int64_vector2longs(v);
    }

    /**
     * This function fills in the supplied vector with the number of
     * bytes downloaded of each file in this torrent. The progress values are
     * ordered the same as the files in the torrent_info. This operation is
     * not very cheap. Its complexity is *O(n + mj)*. Where *n* is the number
     * of files, *m* is the number of downloading pieces and *j* is the
     * number of blocks in a piece.
     *
     * @return the file progress
     */
    public long[] fileProgress() {
        int64_vector v = new int64_vector();
        th.file_progress(v);
        return Vectors.int64_vector2longs(v);
    }

    /**
     * The path to the directory where this torrent's files are stored.
     * It's typically the path as was given to async_add_torrent() or
     * add_torrent() when this torrent was started.
     *
     * @return the path to the directory where this torrent's files are stored
     */
    public String savePath() {
        torrent_status ts = th.status(torrent_handle.query_save_path);
        return ts.getSave_path();
    }

    /**
     * The name of the torrent. Typically this is derived from the
     * .torrent file. In case the torrent was started without metadata,
     * and hasn't completely received it yet, it returns the name given
     * to it when added to the session.
     *
     * @return the name
     */
    public String name() {
        torrent_status ts = th.status(torrent_handle.query_name);
        return ts.getName();
    }

    /**
     * Moves the file(s) that this torrent are currently seeding from or
     * downloading to. If the given {@code savePath} is not located on the same
     * drive as the original save path, the files will be copied to the new
     * drive and removed from their original location. This will block all
     * other disk IO, and other torrents download and upload rates may drop
     * while copying the file.
     * <p>
     * Since disk IO is performed in a separate thread, this operation is
     * also asynchronous. Once the operation completes, the
     * {@link com.frostwire.jlibtorrent.alerts.StorageMovedAlert} is generated,
     * with the new path as the message. If the move fails for some reason,
     * {@link com.frostwire.jlibtorrent.alerts.StorageMovedFailedAlert}
     * generated instead, containing the error message.
     * <p>
     * The {@code flags} argument determines the behavior of the copying/moving
     * of the files in the torrent.
     * <p>
     * Files that have been renamed to have absolute paths are not moved by
     * this function. Keep in mind that files that don't belong to the
     * torrent but are stored in the torrent's directory may be moved as
     * well. This goes for files that have been renamed to absolute paths
     * that still end up inside the save path.
     *
     * @param savePath the new save path
     * @param flags    the move behavior flags
     */
    public void moveStorage(String savePath, MoveFlags flags) {
        th.move_storage(savePath, flags.swig());
    }

    /**
     * Sames as calling  with empty flags.
     *
     * @param savePath the new path
     * @see #moveStorage(String, MoveFlags)
     */
    public void moveStorage(String savePath) {
        th.move_storage(savePath);
    }

    /**
     * Renames the file with the given index asynchronously. The rename
     * operation is complete when either a {@link com.frostwire.jlibtorrent.alerts.FileRenamedAlert}  or
     * {@link com.frostwire.jlibtorrent.alerts.FileRenameFailedAlert} is posted.
     *
     * @param index the index, counted from 0
     * @param newName
     */
    public void renameFile(int index, String newName) {
        th.rename_file(index, newName);
    }

    /**
     * Whether every bit of {@code flag} is set on this torrent right now.
     * <pre>{@code
     * if (th.hasFlag(TorrentFlags.SEQUENTIAL_DOWNLOAD)) { ... }
     * }</pre>
     *
     * @param flag one flag from {@link TorrentFlags}, or several that must all be set
     * @return true when the flag is set; false also for an invalid handle
     * @see #flags()
     */
    public boolean hasFlag(torrent_flags_t flag) {
        return th.is_valid() && TorrentFlags.has(th.flags(), flag);
    }

    /**
     * Whether libtorrent has this torrent flagged as an I2P torrent (see {@link TorrentFlags#I2P_TORRENT}).
     *
     * @return true for an I2P torrent
     */
    public boolean isI2pTorrent() {
        return hasFlag(TorrentFlags.I2P_TORRENT);
    }

    /**
     * Which peer networks this torrent was added with: the explicit choice of
     * {@link AddTorrentParams#peerNetworks(PeerNetworks)}, or {@link PeerNetworks#AUTO} when none was made
     * (then {@link #isI2pTorrent()} and the session's {@code allow_i2p_mixed} setting decide).
     * The choice cannot be changed on a running torrent.
     *
     * @return the peer networks of the torrent; {@link PeerNetworks#AUTO} for an invalid handle
     */
    public PeerNetworks peerNetworks() {
        if (!th.is_valid()) {
            return PeerNetworks.AUTO;
        }
        return PeerNetworks.fromFlags(th.flags());
    }

    /**
     * The info-hashes of the torrent, the v1 and the v2 one for a hybrid torrent.
     *
     * @return the info-hashes, which have neither version for an invalid handle
     */
    public InfoHash infoHashes() {
        return new InfoHash(th.info_hashes());
    }

    /**
     * A number that identifies the torrent in its session for as long as it is in it, the same for every
     * handle to it. It is what {@link #equals(Object)} compares.
     *
     * @return the torrent id, 0 for an invalid handle
     */
    public long id() {
        return th.id();
    }

    /**
     * Asks the torrent to connect to a peer now, as if the peer had been found by the tracker or the DHT.
     * It does nothing when the torrent does not allow the peer's network (see {@link PeerNetworks}) and the
     * connection attempt may still fail later: its outcome is reported through alerts.
     *
     * @param peer the address and port of the peer
     */
    public void connectPeer(TcpEndpoint peer) {
        th.connect_peer(peer.swig());
    }

    /**
     * Asks the torrent to connect to an I2P peer, given the SHA-256 hash of its destination (what
     * {@code PeerInfo.i2pDestination()} gives). It needs a session with an I2P SAM bridge configured.
     *
     * @param i2pDestination the SHA-256 hash of the peer's I2P destination
     */
    public void connectPeer(Sha256Hash i2pDestination) {
        th.connect_peer(i2pDestination.swig());
    }

    /**
     * Two handles are equal when they refer to the same torrent of the same session, which includes two
     * invalid handles.
     *
     * @param o the object to compare with
     * @return true when {@code o} is a handle to the same torrent
     */
    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof TorrentHandle)) {
            return false;
        }
        return th.op_eq(((TorrentHandle) o).th);
    }

    /**
     * A hash code consistent with {@link #equals(Object)}.
     *
     * @return the hash code
     */
    @Override
    public int hashCode() {
        return Long.hashCode(th.id());
    }
}
