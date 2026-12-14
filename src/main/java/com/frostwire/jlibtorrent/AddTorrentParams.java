package com.frostwire.jlibtorrent;

import com.frostwire.jlibtorrent.swig.*;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Configuration parameters for adding a torrent to the session.
 * <p>
 * {@code AddTorrentParams} is a configuration bundle that specifies everything needed
 * to add a torrent to a session. You must provide one of three sources:
 * <ul>
 *   <li><b>Torrent File:</b>  - Direct .torrent file</li>
 *   <li><b>Magnet Link:</b>  - Magnet link or HTTP URL to .torrent</li>
 *   <li><b>Info-Hash Only:</b>  or </li>
 * </ul>
 * <p>
 * Additionally, you must specify  - where to save downloaded files.
 * <p>
 * <b>Creating AddTorrentParams for Different Scenarios:</b>
 * <p>
 * <b>From .torrent File (Most Common):</b>
 * <pre>
 * TorrentInfo ti = new TorrentInfo(new File("ubuntu.torrent"));
 *
 * AddTorrentParams params = new AddTorrentParams();
 * params.torrentInfo(ti);
 * params.savePath("/path/to/downloads");
 *
 * // Optional: Set file priorities
 * Priority[] priorities = {Priority.NORMAL, Priority.IGNORE, Priority.NORMAL};
 * params.filePriorities(priorities);
 *
 * // Optional: Set storage mode
 * params.storageMode(StorageMode.STORAGE_MODE_SPARSE);
 *
 * sm.download(ti, new File("/path/to/downloads"));
 * </pre>
 * <p>
 * <b>From Magnet Link:</b>
 * <pre>
 * String magnetLink = "magnet:?xt=urn:btih:C1939CA413B9302..." +
 *                     "&amp;dn=Ubuntu+20.04.iso&amp;tr=http%3A%2F%2Ftracker.example.com";
 *
 * AddTorrentParams params = new AddTorrentParams();
 * params.url(magnetLink);
 * params.savePath("/path/to/downloads");
 *
 * // The session will fetch metadata from peers
 * // Listen for METADATA_RECEIVED alert to know when ready
 * </pre>
 * <p>
 * <b>From Info-Hash Only (DHT/PEX Discovery):</b>
 * <pre>
 * // You have an info-hash, no metadata yet
 * Sha1Hash infoHash = new Sha1Hash("d8e8fca2dc0f896fd7cb4cb0031ba249");
 *
 * AddTorrentParams params = new AddTorrentParams();
 * params.infoHashV1(infoHash);
 * params.name("Unknown Torrent");  // Temporary name until metadata arrives
 * params.savePath("/path/to/downloads");
 *
 * // Session will download metadata from peers
 * </pre>
 * <p>
 * <b>Advanced Configuration:</b>
 * <pre>
 * AddTorrentParams params = new AddTorrentParams();
 * params.torrentInfo(ti);
 * params.savePath("/path/to/downloads");
 *
 * // Advanced options:
 * params.resume(resumeData);            // Resume from saved state
 * params.filePriorities(priorities);    // Skip some files
 * params.storageMode(StorageMode.STORAGE_MODE_ALLOCATE); // Pre-allocate
 *
 * // Flags control behavior
 * params.flags(new torrent_flags_t());  // Can set multiple flags
 * params.name("Custom Name");           // For display
 * params.comment("Download added via API");
 *
 * // Ports and endpoints
 * List&lt;TcpEndpoint&gt; peers = ...;
 * params.peers(peers);  // Pre-seed with known peers
 *
 * // Max upload rate for this torrent
 * params.uploadLimit(500 * 1024);  // 500 KB/s max
 * </pre>
 * <p>
 * <b>Metadata Extensions:</b>
 * When adding a torrent with only an info-hash (no .torrent file), metadata must be
 * downloaded from peers. This requires BEP 9 support (metadata extension) on peers.
 * <pre>
 * AddTorrentParams params = new AddTorrentParams();
 * params.infoHashV1(sha1Hash);
 * params.savePath("/downloads");
 *
 * // Listen for metadata updates
 * sm.addListener(new AlertListener() {
 *     public int[] types() {
 *         return new int[] {AlertType.METADATA_RECEIVED.swig()};
 *     }
 *
 *     public void alert(Alert&lt;?&gt; alert) {
 *         if (alert instanceof MetadataReceivedAlert) {
 *             System.out.println("Metadata received!");
 *             TorrentHandle th = ((MetadataReceivedAlert) alert).handle();
 *         }
 *     }
 * });
 * </pre>
 * <p>
 * <b>Resume Data:</b>
 * You can resume an incomplete download using saved resume data:
 * <pre>
 * // From a previous session
 * byte[] resumeData = Files.readAllBytes(Paths.get("resume.data"));
 *
 * AddTorrentParams params = new AddTorrentParams();
 * params.torrentInfo(ti);
 * params.savePath("/path/to/downloads");
 * params.resume(resumeData);  // Skip checking already-downloaded pieces
 *
 * // This resumes quickly without re-checking files
 * </pre>
 *
 * @see SessionManager#download(TorrentInfo, java.io.File) - Simplified download method
 * @see SessionHandle#addTorrent(AddTorrentParams, ErrorCode) - Add with params
 * @see SessionHandle#asyncAddTorrent(AddTorrentParams) - Add asynchronously
 * @see Priority - For file priorities
 * @see StorageMode - For disk allocation strategy
 *
 * @author gubatron
 * @author aldenml
 */
public final class AddTorrentParams {

    private final add_torrent_params p;

    /**
     * The native object
     *
     * @param p the native object
     */
    public AddTorrentParams(add_torrent_params p) {
        this.p = p;
    }

    /**
     * Creates an empty parameters object with the default storage.
     */
    public AddTorrentParams() {
        this(add_torrent_params.create_instance());
    }

    /**
     * Returns the native object these parameters wrap.
     *
     * @return the native object
     */
    public add_torrent_params swig() {
        return p;
    }

    /**
     * Filled in by the constructor. It is used for forward binary compatibility.
     *
     * @return the version
     */
    public int version() {
        return p.getVersion();
    }

    /**
     *  object with the torrent to add.
     *
     * @return the torrent info or null if not set
     */
    public TorrentInfo torrentInfo() {
        torrent_info ti = p.ti_ptr();
        return ti != null && ti.is_valid() ? new TorrentInfo(ti) : null;
    }

    /**
     *  object with the torrent to add.
     *
     * @param ti the torrent info
     */
    public void torrentInfo(TorrentInfo ti) {
        ti.applyTo(p);
    }

    /**
     * If the torrent doesn't have a tracker, but relies on the DHT to find
     * peers, the  can specify tracker URLs for the
     * torrent.
     *
     * @return the list of trackers
     */
    public ArrayList<String> trackers() {
        string_vector v = p.get_trackers();
        int size = (int) v.size();
        ArrayList<String> l = new ArrayList<>();

        for (int i = 0; i < size; i++) {
            l.add(v.get(i));
        }

        return l;
    }

    /**
     * If the torrent doesn't have a tracker, but relies on the DHT to find
     * peers, this method can specify tracker URLs for the torrent.
     *
     * @param value the list of trackers
     */
    public void trackers(List<String> value) {
        string_vector v = new string_vector(value);
        p.set_trackers(v);
    }

    /**
     * The tiers the URLs in  belong to. Trackers belonging to
     * different tiers may be treated differently, as defined by the multi
     * tracker extension. This is optional, if not specified trackers are
     * assumed to be part of tier 0, or whichever the last tier was as
     * iterating over the trackers.
     *
     * @return the list of trackers tiers
     */
    public ArrayList<Integer> trackerTiers() {
        int_vector v = p.get_tracker_tiers();
        int size = (int) v.size();
        ArrayList<Integer> l = new ArrayList<>();

        for (int i = 0; i < size; i++) {
            l.add(v.get(i));
        }

        return l;
    }

    /**
     * The tiers the URLs in  belong to. Trackers belonging to
     * different tiers may be treated differently, as defined by the multi
     * tracker extension. This is optional, if not specified trackers are
     * assumed to be part of tier 0, or whichever the last tier was as
     * iterating over the trackers.
     *
     * @param value the list of trackers tiers
     */
    public void trackerTiers(List<Integer> value) {
        p.set_tracker_tiers(new int_vector(value));
    }

    /**
     * A list of hostname and port pairs, representing DHT nodes to be added
     * to the session (if DHT is enabled). The hostname may be an IP address.
     *
     * @return the list of DHT nodes
     */
    public ArrayList<Pair<String, Integer>> dhtNodes() {
        string_int_pair_vector v = p.get_dht_nodes();
        int size = (int) v.size();
        ArrayList<Pair<String, Integer>> l = new ArrayList<>();

        for (int i = 0; i < size; i++) {
            string_int_pair n = v.get(i);
            l.add(new Pair<>(n.getFirst(), n.getSecond()));
        }

        return l;
    }

    /**
     * Returns which leaf hashes of the BitTorrent v2 merkle trees are known to be verified, per file. It
     * is part of the resume data of a v2 torrent.
     *
     * @return one list of flags per file, or an empty list when there is no such data
     */
    public List<List<Boolean>> get_verified_leaf_hashes() {
        bitfield_vector verifiedLeafHashes = p.get_verified_leaf_hashes();

        int size = (int) verifiedLeafHashes.size();
        if (verifiedLeafHashes.isEmpty()) {
            return Collections.emptyList();
        }
        List<List<Boolean>> result = new ArrayList<>();
        for (int i = 0; i < size; i++) {
            bitfield verifiedLeafHash = verifiedLeafHashes.get(i);
            int size2 = (int) verifiedLeafHash.size();
            List<Boolean> inner = new ArrayList<>();
            for (int j = 0; j < size2; j++) {
                inner.add(verifiedLeafHash.op_at(j));
            }
            result.add(inner);
        }
        return result;
    }

    /**
     * A list of hostname and port pairs, representing DHT nodes to be added
     * to the session (if DHT is enabled). The hostname may be an IP address.
     *
     * @param value the list of DHT nodes
     */
    public void dhtNodes(List<Pair<String, Integer>> value) {
        string_int_pair_vector v = new string_int_pair_vector();

        for (Pair<String, Integer> p : value) {
            v.add(p.to_string_int_pair());
        }

        p.set_dht_nodes(v);
    }

    /**
     * Returns the display name of the torrent. It is used while the torrent has no metadata and is
     * replaced by the name in the metadata once it arrives.
     *
     * @return the name; empty when none is set
     */
    public String name() {
        return p.getName();
    }

    /**
     * Sets the display name of the torrent, used while the torrent has no metadata (for example when
     * adding a magnet link). It is replaced by the name in the metadata once it arrives.
     *
     * @param value the name
     */
    public void name(String value) {
        p.setName(value);
    }

    /**
     * The path where the torrent is or will be stored. Note that this may
     * also be stored in resume data. If you want the save path saved in
     * the resume data to be used, you need to set the
     * flag_use_resume_save_path flag.
     * <p>
     * .. note::
     * On windows this path (and other paths) are interpreted as UNC
     * paths. This means they must use backslashes as directory separators
     *
     * @return the save path
     */
    public String savePath() {
        return p.getSave_path();
    }

    /**
     * The path where the torrent is or will be stored. Note that this may
     * also be stored in resume data. If you want the save path saved in
     * the resume data to be used, you need to set the
     * flag_use_resume_save_path flag.
     * <p>
     * .. note::
     * On windows this path (and other paths) are interpreted as UNC
     * paths. This means they must use backslashes as directory separators
     *
     * @param value the save path
     */
    public void savePath(String value) {
        p.setSave_path(value);
    }

    /**
     * Returns how the downloaded files are laid out on disk.
     *
     * @return the storage mode, see {@link StorageMode}
     */
    public StorageMode storageMode() {
        return StorageMode.fromSwig(p.getStorage_mode().swigValue());
    }

    /**
     * Sets how the downloaded files are laid out on disk. The default is sparse files.
     *
     * @param value the storage mode, see {@link StorageMode}
     */
    public void storageMode(StorageMode value) {
        p.setStorage_mode(storage_mode_t.swigToEnum(value.swig()));
    }

    /**
     * The default tracker id to be used when announcing to trackers. By
     * default this is empty, and no tracker ID is used, since this is an
     * optional argument. If a tracker returns a tracker ID, that ID is used
     * instead of this.
     *
     * @return the trackerid url parameter
     */
    public String trackerId() {
        return p.getTrackerid();
    }

    /**
     * The default tracker id to be used when announcing to trackers. By
     * default this is empty, and no tracker ID is used, since this is an
     * optional argument. If a tracker returns a tracker ID, that ID is used
     * instead of this.
     *
     * @param value the trackerid url parameter
     */
    public void trackerId(String value) {
        p.setTrackerid(value);
    }

    /**
     * Set this to the info hash of the torrent to add in case the info-hash
     * is the only known property of the torrent. i.e. you don't have a
     * .torrent file nor a magnet link.
     *
     * @return the info-hash
     */
    public InfoHash getInfoHashes() {
        return new InfoHash(p.getInfo_hashes());
    }

    /**
     * Set this to the info hash of the torrent to add in case the info-hash
     * is the only known property of the torrent. i.e. you don't have a
     * .torrent file nor a magnet link.
     *
     * @param value the info-hash
     */
    public void setInfoHashes(InfoHash value) {
        p.setInfo_hashes(value.swig());
    }

    /**
     * Returns the maximum number of simultaneous upload slots (unchoked peers) of the torrent, as set in
     * these parameters.
     *
     * @return the maximum; {@code -1} for no limit of its own
     */
    public int maxUploads() {
        return p.getMax_uploads();
    }

    /**
     * Sets the maximum number of simultaneous upload slots (unchoked peers) of the torrent when it is
     * added.
     *
     * @param value the maximum; {@code -1} for no limit of its own
     */
    public void maxUploads(int value) {
        p.setMax_uploads(value);
    }

    /**
     * Returns the maximum number of peer connections of the torrent, as set in these parameters.
     *
     * @return the maximum; {@code -1} for no limit of its own
     */
    public int maxConnections() {
        return p.getMax_connections();
    }

    /**
     * Sets the maximum number of peer connections of the torrent when it is added.
     *
     * @param value the maximum; {@code -1} for no limit of its own
     */
    public void maxConnections(int value) {
        p.setMax_connections(value);
    }

    /**
     * Returns the upload rate limit of the torrent, as set in these parameters.
     *
     * @return bytes per second; {@code -1} for no limit of its own
     */
    public int uploadLimit() {
        return p.getUpload_limit();
    }

    /**
     * Sets the upload rate limit of the torrent when it is added. See {@link
     * TorrentHandle#setUploadLimit(int)} for how limits combine with the session-wide one.
     *
     * @param value bytes per second; {@code -1} for no limit of its own
     */
    public void uploadLimit(int value) {
        p.setUpload_limit(value);
    }

    /**
     * Returns the download rate limit of the torrent, as set in these parameters.
     *
     * @return bytes per second; {@code -1} for no limit of its own
     */
    public int downloadLimit() {
        return p.getDownload_limit();
    }

    /**
     * Sets the download rate limit of the torrent when it is added. See {@link
     * TorrentHandle#setDownloadLimit(int)} for how limits combine with the session-wide one.
     *
     * @param value bytes per second; {@code -1} for no limit of its own
     */
    public void downloadLimit(int value) {
        p.setDownload_limit(value);
    }

    /**
     * Flags controlling aspects of this torrent and how it's added.
     *
     * @return the flags
     */
    public torrent_flags_t flags() {
        return p.getFlags();
    }

    /**
     * Flags controlling aspects of this torrent and how it's added.
     *
     * @param flags the flags
     */
    public void flags(torrent_flags_t flags) {
        p.setFlags(flags);
    }

    /**
     * Which peer networks the torrent may use, as set by {@link #peerNetworks(PeerNetworks)} or by flags.
     *
     * @return the choice made in the flags, {@link PeerNetworks#AUTO} when neither network flag is set
     */
    public PeerNetworks peerNetworks() {
        return PeerNetworks.fromFlags(p.getFlags());
    }

    /**
     * Chooses which peer networks the torrent may use: I2P only, clearnet only, both, or the automatic policy
     * (the default). Every other flag is kept. The choice is final once the torrent is added, and it is saved in
     * resume data.
     *
     * @param networks the choice, see {@link PeerNetworks}
     */
    public void peerNetworks(PeerNetworks networks) {
        p.setFlags(networks.applyTo(p.getFlags()));
    }

    /**
     * Url seeds to be added to the torrent (`BEP 17`_).
     *
     * @return the url seeds
     */
    public ArrayList<String> urlSeeds() {
        return (ArrayList<String>) Vectors.string_vector2list(p.get_url_seeds());
    }

    /**
     * Url seeds to be added to the torrent (`BEP 17`_).
     *
     * @param value the url seeds
     */
    public void urlSeeds(List<String> value) {
        p.set_url_seeds(new string_vector(value));
    }

    /**
     * Can be set to control the initial file priorities when adding a
     * torrent. The semantics are the same as for
     * {@link TorrentHandle#prioritizeFiles(Priority[])}.
     *
     * @param priorities the priorities
     */
    public void filePriorities(Priority[] priorities) {
        p.set_file_priorities2(Priority.array2byte_vector(priorities));
    }

    /**
     * This sets the priorities for each individual piece in the torrent. Each
     * element in the vector represent the piece with the same index. If you
     * set both file- and piece priorities, file priorities will take
     * precedence.
     *
     * @param priorities the priorities
     */
    public void piecePriorities(Priority[] priorities) {
        p.set_piece_priorities2(Priority.array2byte_vector(priorities));
    }

    /**
     * Peers to add to the torrent, to be tried to be connected to as
     * bittorrent peers.
     *
     * @return the peers list
     */
    public ArrayList<TcpEndpoint> peers() {
        tcp_endpoint_vector v = p.get_peers();
        int size = (int) v.size();
        ArrayList<TcpEndpoint> l = new ArrayList<>();

        for (int i = 0; i < size; i++) {
            l.add(new TcpEndpoint(v.get(i)));
        }

        return l;
    }

    /**
     * Peers to add to the torrent, to be tried to be connected to as
     * bittorrent peers.
     *
     * @param value the peers list
     */
    public void peers(List<TcpEndpoint> value) {
        List<tcp_endpoint> tcpEndpoints = value.stream()
                .map(tcpEndpointJava -> tcpEndpointJava.swig())  // Assuming TcpEndpoint has getCPtr()
                .collect(Collectors.toList());
        p.set_peers(new tcp_endpoint_vector(tcpEndpoints));
    }

    /**
     * Peers banned from this torrent. The will not be connected to.
     *
     * @return the peers list
     */
    public ArrayList<TcpEndpoint> bannedPeers() {
        tcp_endpoint_vector v = p.get_banned_peers();
        int size = (int) v.size();
        ArrayList<TcpEndpoint> l = new ArrayList<>();

        for (int i = 0; i < size; i++) {
            l.add(new TcpEndpoint(v.get(i)));
        }

        return l;
    }

    /**
     * Peers banned from this torrent. The will not be connected to.
     *
     * @param value the peers list
     */
    public void bannedPeers(List<TcpEndpoint> value) {
        tcp_endpoint_vector v = new tcp_endpoint_vector();

        for (TcpEndpoint endp : value) {
            v.add(endp.swig());
        }

        p.set_banned_peers(v);
    }

    /**
     * Creates parameters with libtorrent's default storage (files on disk).
     *
     * @return a new instance
     */
    public static AddTorrentParams createInstance() {
        return new AddTorrentParams(add_torrent_params.create_instance());
    }

//    /**
//     * @return an instance with a disabled storage
//     */
//    public static AddTorrentParams createInstanceDisabledStorage() {
//        return new AddTorrentParams(add_torrent_params.create_instance_disabled_storage());
//    }
//
//    /**
//     * @return an instance with a zero storage
//     */
//    public static AddTorrentParams createInstanceZeroStorage() {
//        return new AddTorrentParams(add_torrent_params.create_instance_zero_storage());
//    }

    /**
     * Helper function to parse a magnet uri and fill the parameters.
     *
     * @param uri the magnet uri
     * @return the params object filled with the data from the magnet
     */
    public static AddTorrentParams parseMagnetUri(String uri) {
        error_code ec = new error_code();
        try {
            add_torrent_params params = add_torrent_params.parse_magnet_uri(uri, ec);
            if (ec.value() != 0) {
                params.delete();
                throw new IllegalArgumentException("Invalid magnet uri: " + ec.message());
            }
            return new AddTorrentParams(params);
        } finally {
            ec.delete();
        }
    }

    /**
     * Turns the resume data in an `AddTorrentParams` object
     * into a bencoded structure.
     */
    public static Entry writeResumeData(AddTorrentParams params) {
        entry e = libtorrent.write_resume_data(params.swig());
        return new Entry(e);
    }

    /**
     * Reads the resume data a torrent saved ({@link #writeResumeData(AddTorrentParams)} bencoded, as in the
     * {@link com.frostwire.jlibtorrent.alerts.SaveResumeDataAlert}) back into parameters that can be passed to the
     * session to add the torrent again. The torrent flags of the data are applied, among them the peer networks
     * ({@link #peerNetworks()}).
     * <p>
     * Resume data saved while the torrent was checking its files holds a have-pieces bitfield with fewer bits than
     * the torrent has pieces: it covers the pieces checked so far, rounded down to a multiple of 8, and checking
     * resumes from its end when the torrent is added again.
     * <pre>{@code
     * AddTorrentParams params = AddTorrentParams.readResumeData(Files.readAllBytes(resumeFile.toPath()));
     * params.savePath(saveDir.getAbsolutePath());
     * }</pre>
     *
     * @param data the bencoded resume data
     * @return the parameters
     * @throws IllegalArgumentException if {@code data} is not valid resume data
     */
    public static AddTorrentParams readResumeData(byte[] data) {
        byte_vector v = Vectors.bytes2byte_vector(data);
        error_code ec = new error_code();
        try {
            add_torrent_params params = add_torrent_params.read_resume_data(v, ec);
            if (ec.value() != 0) {
                params.delete();
                throw new IllegalArgumentException("Invalid resume data: " + ec.message());
            }
            return new AddTorrentParams(params);
        } finally {
            ec.delete();
            v.delete();
        }
    }
}
