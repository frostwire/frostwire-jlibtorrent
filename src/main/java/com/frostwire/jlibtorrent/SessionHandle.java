package com.frostwire.jlibtorrent;

import com.frostwire.jlibtorrent.alerts.DhtImmutableItemAlert;
import com.frostwire.jlibtorrent.alerts.DhtMutableItemAlert;
import com.frostwire.jlibtorrent.swig.*;

import java.util.ArrayList;
import java.util.List;

/**
 * The session holds all state that spans multiple torrents. Among other
 * things it runs the network loop and manages all torrents. Once it's
 * created, the session object will spawn the main thread that will do all
 * the work. The main thread will be idle as long it doesn't have any
 * torrents to participate in.
 * <p>
 * This class belongs to a middle logical layer of abstraction. It's a wrapper
 * of the underlying swig session object (from libtorrent), but it does not
 * expose all the raw features.
 *
 * @author gubatron
 * @author aldenml
 */
public class SessionHandle {

    private static final Logger LOG = Logger.getLogger(SessionHandle.class);

    /**
     * Delete the files belonging to the torrent from disk,
     * including the part-file, if there is one.
     */
    public static final remove_flags_t DELETE_FILES = session_handle.delete_files;

    /**
     * Delete just the part-file associated with this torrent.
     */
    public static final remove_flags_t DELETE_PARTFILE = session_handle.delete_partfile;

    /**
     * DHT announce flag: announce to the DHT as a seed (libtorrent's {@code dht::announce::seed}). For {@link #dhtAnnounce(Sha1Hash, int, byte)}.
     */
    public static final int DHT_ANNOUNCE_SEED = 1;

    /**
     * DHT announce flag: set the BEP 5 {@code implied_port} flag, which tells the network to use the source UDP port of the
     * announce as the listen port instead of the one in the message. This may improve NAT traversal when using uTP.
     * For {@link #dhtAnnounce(Sha1Hash, int, byte)}.
     */
    public static final int DHT_ANNOUNCE_IMPLIED_PORT = 1 << 1;

    /**
     * DHT announce flag: the announced port is the port of the SSL listen socket (libtorrent's
     * {@code dht::announce::ssl_torrent}). For {@link #dhtAnnounce(Sha1Hash, int, byte)}.
     */
    public static final int DHT_ANNOUNCE_SSL_TORRENT = 1 << 2;

    /**
     * Load or save state from plugins.
     */
    public static final save_state_flags_t SAVE_EXTENSION_STATE = session_handle.save_extension_state;

    /**
     * Load or save state of IP filter set in the session.
     */
    public static final save_state_flags_t SAVE_IP_FILTER = session_handle.save_ip_filter;

    /**
     * Saves dht state such as nodes and node-id, possibly accelerating
     * joining the DHT if provided at next session startup.
     */
    public static final save_state_flags_t SAVE_DHT_STATE = session_handle.save_dht_state;

    /**
     * Saves settings (i.e. the ).
     */
    public static final save_state_flags_t SAVE_SETTINGS = session_handle.save_settings;

    /**
     * This option indicates if the ports are mapped using natpmp
     * and UPnP. If mapping was already made, they are deleted and added
     * again.
     * This only works if natpmp and/or upnp are configured to be enabled.
     */
    public static final reopen_network_flags_t REOPEN_MAP_PORTS = session_handle.reopen_map_ports;

    /**
     * When set, the session will start paused. Call SessionHandle::resume() to start.
     */
    public static final session_flags_t PAUSED = session_handle.paused;

    /**
     * Port mapping protocol for {@link #addPortMapping(PortmapProtocol, int, int)}: map a TCP port.
     */
    public static final portmap_protocol TCP = session_handle.tcp;

    /**
     * Port mapping protocol for {@link #addPortMapping(PortmapProtocol, int, int)}: map a UDP port.
     */
    public static final portmap_protocol UDP = session_handle.udp;


    /**
     * The native session handle every method of this class forwards to.
     */
    protected final session_handle s;

    /**
     * Wraps a native session handle. A {@code SessionHandle} does not own the session: it stays valid only
     * while the session exists, see {@link #isValid()}.
     *
     * @param s the native object
     */
    public SessionHandle(session_handle s) {
        this.s = s;
    }

    /**
     * Returns the native object this handle wraps.
     *
     * @return the native object
     */
    public session_handle swig() {
        return s;
    }

    /**
     * Returns whether this handle still refers to a live session. Once the session has been destroyed every
     * handle to it expires and this returns {@code false}.
     *
     * @return {@code true} while the session exists
     */
    public boolean isValid() {
        return s.is_valid();
    }

    /**
     * Returns the current session state.
     *
     * This can be passed to write_session_params() to save the state to disk
     * and restored using read_session_params() when constructing a new session.
     *
     * The kind of state that's included is all settings, the DHT routing table,
     * possibly plugin-specific state.
     *
     * The flags parameter can be used to only save certain parts of the
     * session state.
     *
     * @param flags specifies to safe certain parts
     * @return the session params
     */
    public SessionParams sessionState(save_state_flags_t flags) {
        return new SessionParams(s.session_state(flags));
    }

    /**
     * Same as  with all
     * the flags bits active.
     *
     * @return the session params
     */
    public SessionParams sessionState() {
        return new SessionParams(s.session_state());
    }

    /**
     * This functions instructs the session to post the
     * {@link com.frostwire.jlibtorrent.alerts.StateUpdateAlert},
     * containing the status of all torrents whose state changed since the
     * last time this function was called.
     * <p>
     * Only torrents who has the state subscription flag set will be
     * included. This flag is on by default. See .
     * the {@code flags} argument is the same as for torrent_handle::status().
     *
     * @param flags or-combination of native values
     */
    public void postTorrentUpdates(status_flags_t flags) {
        s.post_torrent_updates(flags);
    }

    /**
     * This functions instructs the session to post the
     * {@link com.frostwire.jlibtorrent.alerts.StateUpdateAlert},
     * containing the status of all torrents whose state changed since the
     * last time this function was called.
     * <p>
     * Only torrents who has the state subscription flag set will be
     * included.
     */
    public void postTorrentUpdates() {
        s.post_torrent_updates();
    }

    /**
     * This function will post a {@link com.frostwire.jlibtorrent.alerts.SessionStatsAlert} object, containing a
     * snapshot of the performance counters from the internals of libtorrent.
     * To interpret these counters, query the session via
     * session_stats_metrics().
     */
    public void postSessionStats() {
        s.post_session_stats();
    }

    /**
     * This will cause a dht_stats_alert to be posted.
     */
    public void postDhtStats() {
        s.post_dht_stats();
    }

    /**
     * Looks for a torrent with the given info-hash. In case there is such
     * a torrent in the session, a  to that torrent
     * is returned.
     * <p>
     * In case the torrent cannot be found, a null is returned.
     *
     * @param infoHash
     * @return the handle of the torrent, which is invalid if the session has no torrent with that info-hash
     */
    public TorrentHandle findTorrent(Sha1Hash infoHash) {
        torrent_handle th = s.find_torrent(infoHash.swig());

        return th != null && th.is_valid() ? new TorrentHandle(th) : null;
    }

    /**
     * Returns a list of torrent handles to all the
     * torrents currently in the session.
     *
     * @return a list of torrent handles to all the torrents currently in the session
     */
    public List<TorrentHandle> torrents() {
        torrent_handle_vector v = s.get_torrents();
        int size = (int) v.size();

        ArrayList<TorrentHandle> l = new ArrayList<>(size);

        for (int i = 0; i < size; i++) {
            l.add(new TorrentHandle(v.get(i)));
        }

        return l;
    }

    /**
     * You add torrents through the 
     * function where you give an object with all the parameters.
     * The {@code addTorrent} overloads will block
     * until the torrent has been added (or failed to be added) and returns
     * an error code and a . In order to add torrents more
     * efficiently, consider using 
     * which returns immediately, without waiting for the torrent to add.
     * Notification of the torrent being added is sent as
     * {@link com.frostwire.jlibtorrent.alerts.AddTorrentAlert}.
     * <p>
     * The  returned by this method can be used to retrieve
     * information about the torrent's progress, its peers etc. It is also
     * used to abort a torrent.
     * <p>
     * If the torrent you are trying to add already exists in the session (is
     * either queued for checking, being checked or downloading)
     * the error code will be set to {@link libtorrent_errors#duplicate_torrent}
     * unless {@code flag_duplicate_is_error}
     * is set to false. In that case, {@code addTorrent} will return the handle
     * to the existing torrent.
     * <p>
     * All torrent handles must be destructed before the session is destructed!
     *
     * @param params the parameters to create the torrent download
     * @param ec     the error code if no torrent handle was created
     * @return the torrent handle, could be invalid
     */
    public TorrentHandle addTorrent(AddTorrentParams params, ErrorCode ec) {
        error_code e = new error_code();
        try {
            TorrentHandle th = new TorrentHandle(s.add_torrent(params.swig(), e));
            ec.assign(e);  // copies the value and message
            return th;
        } finally {
            e.delete();
        }
    }

    /**
     * Adds a torrent to the session asynchronously. The call returns immediately; when the torrent has been
     * added, an {@code add_torrent_alert} is posted carrying its handle (or the error).
     *
     * @param params what to add and how, see {@link AddTorrentParams}
     */
    public void asyncAddTorrent(AddTorrentParams params) {
        s.async_add_torrent(params.swig());
    }

    /**
     * This method will close all peer connections associated with the torrent and tell the
     * tracker that we've stopped participating in the swarm. This operation cannot fail.
     * When it completes, you will receive a torrent_removed_alert.
     * <p>
     * The optional second argument options can be used to delete all the files downloaded
     * by this torrent. To do so, pass in the value session::delete_files. The removal of
     * the torrent is asynchronous, there is no guarantee that adding the same torrent immediately
     * after it was removed will not throw a libtorrent_exception exception. Once the torrent
     * is deleted, a torrent_deleted_alert is posted.
     *
     * @param th the handle
     */
    public void removeTorrent(TorrentHandle th, remove_flags_t options) {
        if (th.isValid()) {
            s.remove_torrent(th.swig(), options);
        }
    }

    /**
     * This method will close all peer connections associated with the torrent and tell the
     * tracker that we've stopped participating in the swarm. This operation cannot fail.
     * When it completes, you will receive a torrent_removed_alert.
     *
     * @param th
     */
    public void removeTorrent(TorrentHandle th) {
        if (th.isValid()) {
            s.remove_torrent(th.swig());
        }
    }

    /**
     * Pausing the session has the same effect as pausing every torrent in
     * it, except that torrents will not be resumed by the auto-manage
     * mechanism.
     */
    public void pause() {
        s.pause();
    }

    /**
     * Resuming will restore the torrents to their previous paused
     * state. i.e. the session pause state is separate from the torrent pause
     * state. A torrent is inactive if it is paused or if the session is
     * paused.
     */
    public void resume() {
        s.resume();
    }

    /**
     * Returns whether the session is currently paused, see {@link #pause()}.
     *
     * @return {@code true} if the session is paused
     */
    public boolean isPaused() {
        return s.is_paused();
    }

    // starts/stops UPnP, NATPMP or LSD port mappers they are stopped by
    // default These functions are not available in case
    // ``TORRENT_DISABLE_DHT`` is defined. ``start_dht`` starts the dht node
    // and makes the trackerless service available to torrents. The startup
    // state is optional and can contain nodes and the node id from the
    // previous session. The dht node state is a bencoded dictionary with the
    // following entries:
    //
    // nodes
    // 	A list of strings, where each string is a node endpoint encoded in
    // 	binary. If the string is 6 bytes long, it is an IPv4 address of 4
    // 	bytes, encoded in network byte order (big endian), followed by a 2
    // 	byte port number (also network byte order). If the string is 18
    // 	bytes long, it is 16 bytes of IPv6 address followed by a 2 bytes
    // 	port number (also network byte order).
    //
    // node-id
    // 	The node id written as a readable string as a hexadecimal number.
    //
    // ``dht_state`` will return the current state of the dht node, this can
    // be used to start up the node again, passing this entry to
    // ``start_dht``. It is a good idea to save this to disk when the session
    // is closed, and read it up again when starting.
    //
    // If the port the DHT is supposed to listen on is already in use, and
    // exception is thrown, ``asio::error``.
    //
    // ``stop_dht`` stops the dht node.
    //
    // ``add_dht_node`` adds a node to the routing table. This can be used if
    // your client has its own source of bootstrapping nodes.
    //
    // ``set_dht_settings`` sets some parameters available to the dht node.
    // See dht_settings for more information.
    //
    // ``is_dht_running()`` returns true if the DHT support has been started
    // and false
    // otherwise.

    /**
     * Returns whether the DHT node is running.
     *
     * @return {@code true} if the DHT is running
     */
    public boolean isDhtRunning() {
        return s.is_dht_running();
    }

    /**
     * takes a host name and port pair. That endpoint will be
     * pinged, and if a valid DHT reply is received, the node will be added to
     * the routing table.
     *
     * @param node
     */
    public void addDhtNode(Pair<String, Integer> node) {
        s.add_dht_node(node.to_string_int_pair());
    }

    /**
     * Applies the settings specified by the settings pack {@code sp}. This is an
     * asynchronous operation that will return immediately and actually apply
     * the settings to the main thread of libtorrent some time later.
     *
     * @param sp the settings
     */
    public void applySettings(SettingsPack sp) {
        s.apply_settings(sp.swig());
    }

    /**
     * Returns a copy of the session's current settings. Changing the copy has no effect until it is applied
     * with {@code applySettings}.
     *
     * @return a copy of the internal settings
     */
    public SettingsPack settings() {
        return new SettingsPack(s.get_settings());
    }

    /**
     * Adds a port forwarding on UPnP and/or NAT-PMP, using PCP if supported,
     * whichever is enabled. The return value is a handle referring to the
     * port mapping that was just created. Pass it to 
     * to remove it.
     *
     * @param t            the mapping protocol
     * @param externalPort the external port
     * @param localPort    the local port
     * @return the array of port mapping ids
     */
    public int[] addPortMapping(PortmapProtocol t, int externalPort, int localPort) {
        int_vector v = s.add_port_mapping_ex(portmap_protocol.swigToEnum(t.swig()), externalPort, localPort);

        int size = v.size();
        int[] arr = new int[size];

        for (int i = 0; i < size; i++) {
            arr[i] = v.get(i);
        }

        return arr;
    }

    /**
     * Removes a port mapping created by {@link #addPortMapping(PortmapProtocol, int, int)}.
     *
     * @param handle a mapping id returned by {@link #addPortMapping(PortmapProtocol, int, int)}
     */
    public void deletePortMapping(int handle) {
        s.delete_port_mapping_ex(handle);
    }

    /**
     * Instructs the session to reopen all listen and outgoing sockets.
     * <p>
     * It's useful in the case your platform doesn't support the built in
     * IP notifier mechanism, or if you have a better more reliable way to
     * detect changes in the IP routing table.
     *
     * @param options the options
     */
    public void reopenNetworkSockets(reopen_network_flags_t options) {
        s.reopen_network_sockets(options);
    }

    /**
     * Instructs the session to reopen all listen and outgoing sockets.
     * <p>
     * It's useful in the case your platform doesn't support the built in
     * IP notifier mechanism, or if you have a better more reliable way to
     * detect changes in the IP routing table.
     */
    public void reopenNetworkSockets() {
        s.reopen_network_sockets();
    }

    /**
     * Query the DHT for an immutable item at the target hash.
     * the result is posted as a .
     *
     * @param target
     */
    public void dhtGetItem(Sha1Hash target) {
        s.dht_get_item(target.swig());
    }

    /**
     * Query the DHT for a mutable item under the public key {@code key}.
     * this is an ed25519 key. The {@code salt} argument is optional and may be left
     * as an empty string if no salt is to be used.
     * <p>
     * if the item is found in the DHT, a  is
     * posted.
     *
     * @param key
     * @param salt
     */
    public void dhtGetItem(byte[] key, byte[] salt) {
        byte_vector k = Vectors.bytes2byte_vector(key);
        byte_vector sv = Vectors.bytes2byte_vector(salt);
        try {
            s.dht_get_item(k, sv);  // copied before the request is queued
        } finally {
            k.delete();
            sv.delete();
        }
    }

    /**
     * Store the given bencoded data as an immutable item in the DHT.
     * the returned hash is the key that is to be used to look the item
     * up again. It's just the sha-1 hash of the bencoded form of the
     * structure.
     *
     * @param entry
     * @return the key of the item in the DHT, the SHA-1 hash of the bencoded data
     */
    public Sha1Hash dhtPutItem(Entry entry) {
        return new Sha1Hash(s.dht_put_item(entry.swig()));
    }

    /**
     * Stores a mutable item (BEP 44) in the DHT under the given public key and salt.
     * <p>
     * The value of the item becomes {@code entry}. The sequence number is the one currently stored in the DHT
     * for this key and salt plus one ({@code 1} when nothing is stored yet), and the item is signed with
     * {@code privateKey}; to replace an item you do not need to read it first. When the operation completes a
     * {@code dht_put_alert} is posted. The key material is copied before the request is queued.
     *
     * @param publicKey the public key of the item (an Ed25519 key, see {@link Ed25519})
     * @param privateKey the matching private key, used to sign the item
     * @param entry the value to store
     * @param salt the salt that, with the public key, selects the item; an empty array for none
     */
    public void dhtPutItem(byte[] publicKey, byte[] privateKey, Entry entry, byte[] salt) {
        byte_vector pub = Vectors.bytes2byte_vector(publicKey);
        byte_vector priv = Vectors.bytes2byte_vector(privateKey);
        byte_vector sv = Vectors.bytes2byte_vector(salt);
        try {
            s.dht_put_item(pub, priv, entry.swig(), sv);  // copied before the request is queued
        } finally {
            pub.delete();
            priv.delete();
            sv.delete();
        }
    }

    /**
     * Issues a DHT {@code get_peers} request for the info-hash. The peers found are posted back in a
     * {@code dht_get_peers_reply_alert}.
     *
     * @param infoHash the info-hash to look up
     */
    public void dhtGetPeers(Sha1Hash infoHash) {
        s.dht_get_peers(infoHash.swig());
    }

    /**
     * Issues a DHT announce request for the info-hash, advertising the given port.
     * <p>
     * This is meant for advanced, custom use of the DHT: torrents that are eligible to be announced to the DHT
     * are announced automatically by libtorrent. This call is not affected by the {@code announce_port} setting.
     *
     * @param infoHash the info-hash to announce
     * @param port the port to advertise; {@code 0} implies the source port of the DHT message
     * @param flags a combination of {@link #DHT_ANNOUNCE_SEED}, {@link #DHT_ANNOUNCE_IMPLIED_PORT} and
     *              {@link #DHT_ANNOUNCE_SSL_TORRENT}
     */
    public void dhtAnnounce(Sha1Hash infoHash, int port, byte flags) {
        s.dht_announce_ex(infoHash.swig(), port, flags);
    }

    /**
     * Issues a DHT announce request for the info-hash with the default port ({@code 0}, which implies the source
     * port of the DHT message) and no flags. See {@link #dhtAnnounce(Sha1Hash, int, byte)}.
     *
     * @param infoHash the info-hash to announce
     */
    public void dhtAnnounce(Sha1Hash infoHash) {
        s.dht_announce_ex(infoHash.swig());
    }

    /**
     * Sends an arbitrary DHT request directly to an endpoint. It is intended for use by plugins.
     * <p>
     * When a response arrives or the request times out, a {@code dht_direct_response_alert} is posted with the
     * response (if any) and {@code userdata}. It is always posted, whatever the alert mask. The request is not
     * subject to the IP filter: the endpoint is queried even if the filter blocks it.
     *
     * @param endp the node to send the request to
     * @param entry the request, a bencoded dictionary
     * @param userdata a value handed back in the response alert
     */
    public void dhtDirectRequest(UdpEndpoint endp, Entry entry, long userdata) {
        s.dht_direct_request(endp.swig(), entry.swig(), userdata);
    }

    /**
     * Sends an arbitrary DHT request directly to an endpoint, without user data.
     * See {@link #dhtDirectRequest(UdpEndpoint, Entry, long)}.
     *
     * @param endp the node to send the request to
     * @param entry the request, a bencoded dictionary
     */
    public void dhtDirectRequest(UdpEndpoint endp, Entry entry) {
        s.dht_direct_request(endp.swig(), entry.swig());
    }

    /**
     * returns the port we ended up listening on. Since you
     * just pass a port-range to the constructor and to ``listen_on()``, to
     * know which port it ended up using, you have to ask the session using
     * this function.
     *
     * @return the port we ended up listening on
     */
    public int getListenPort() {
        return s.listen_port();
    }

    /**
     * Returns the port used for incoming SSL connections.
     *
     * @return the SSL listen port, or {@code 0} if no SSL listen port is open
     */
    public int getSslListenPort() {
        return s.ssl_listen_port();
    }

    /**
     * will tell you whether the session has
     * successfully opened a listening port. If it hasn't, this function will
     * return false, and then you can use ``listen_on()`` to make another
     * attempt.
     *
     * @return {@code true} if listening
     */
    public boolean isListening() {
        return s.is_listening();
    }

    /**
     * A copy of the IP filter of the session: the ranges that are blocked. Changing the copy does not
     * change the session, see {@link #ipFilter(IpFilter)}. The caller owns it and may
     * {@link IpFilter#close() close} it.
     *
     * @return a copy of the filter, empty when none was set
     */
    public IpFilter ipFilter() {
        return new IpFilter(s.get_ip_filter());
    }

    /**
     * Replaces the IP filter of the session with a copy of {@code filter}: the ranges it blocks are refused
     * for the torrents that apply the filter, see {@link TorrentFlags#APPLY_IP_FILTER}. Peers that are
     * already connected and now blocked are disconnected.
     *
     * @param filter the new filter; an empty one removes all the blocked ranges
     */
    public void ipFilter(IpFilter filter) {
        s.set_ip_filter(filter.swig());
    }
}
