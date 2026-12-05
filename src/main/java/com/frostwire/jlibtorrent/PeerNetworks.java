package com.frostwire.jlibtorrent;

import com.frostwire.jlibtorrent.swig.torrent_flags_t;

/**
 * Which peer networks one torrent may use: I2P, clearnet, both, or the session's automatic policy.
 * <p>
 * It is the Java view of the {@link TorrentFlags#ALLOW_I2P_PEERS} and
 * {@link TorrentFlags#ALLOW_CLEARNET_PEERS} flags (libtorrent 2.1.4), so applications do not combine
 * flag bits by hand. Clearnet is everything that is not I2P: TCP, uTP, WebRTC, web seeds, the DHT,
 * local service discovery and non-I2P trackers.
 * <pre>{@code
 * AddTorrentParams params = AddTorrentParams.parseMagnetUri(uri);
 * params.peerNetworks(PeerNetworks.I2P_ONLY);
 * session.swig().add_torrent(params.swig(), ec);   // or SessionHandle.addTorrent(params, ec)
 *
 * TorrentHandle th = ...;
 * if (th.peerNetworks() == PeerNetworks.MIXED) { ... }
 * }</pre>
 * The choice is made when the torrent is added and cannot be changed on a running torrent. It is
 * saved in resume data, so it survives a restart. To change it, remove the torrent and add it back
 * with the new value and its resume data.
 *
 * @see TorrentFlags#I2P_TORRENT
 */
public enum PeerNetworks {

    /**
     * Neither flag is set: an I2P torrent (see {@link TorrentFlags#I2P_TORRENT}) only uses I2P peers
     * unless the {@code allow_i2p_mixed} setting is on, and every other torrent uses both networks.
     */
    AUTO(false, false),

    /**
     * Only I2P peers: no clearnet peers, trackers, DHT or web seeds.
     */
    I2P_ONLY(true, false),

    /**
     * Only clearnet peers: the torrent never talks to I2P peers or I2P trackers.
     */
    CLEARNET_ONLY(false, true),

    /**
     * Both I2P and clearnet peers, whatever the {@code allow_i2p_mixed} setting says.
     */
    MIXED(true, true);

    private final boolean i2p;
    private final boolean clearnet;

    PeerNetworks(boolean i2p, boolean clearnet) {
        this.i2p = i2p;
        this.clearnet = clearnet;
    }

    /**
     * Whether this choice sets {@link TorrentFlags#ALLOW_I2P_PEERS}. It is false for {@link #AUTO},
     * where I2P peers are allowed or not by the automatic policy, not by this flag.
     *
     * @return true for {@link #I2P_ONLY} and {@link #MIXED}
     */
    public boolean allowsI2p() {
        return i2p;
    }

    /**
     * Whether this choice sets {@link TorrentFlags#ALLOW_CLEARNET_PEERS}. It is false for
     * {@link #AUTO}, where clearnet peers are allowed or not by the automatic policy, not by this
     * flag.
     *
     * @return true for {@link #CLEARNET_ONLY} and {@link #MIXED}
     */
    public boolean allowsClearnet() {
        return clearnet;
    }

    /**
     * The torrent flag bits of this choice, to OR into the flags of a torrent being added.
     *
     * @return {@link TorrentFlags#ALLOW_I2P_PEERS}, {@link TorrentFlags#ALLOW_CLEARNET_PEERS}, both,
     * or an empty set for {@link #AUTO}; a new object the caller owns
     */
    public torrent_flags_t flags() {
        torrent_flags_t f = new torrent_flags_t();
        if (i2p) {
            f = f.or_(TorrentFlags.ALLOW_I2P_PEERS);
        }
        if (clearnet) {
            f = f.or_(TorrentFlags.ALLOW_CLEARNET_PEERS);
        }
        return f;
    }

    /**
     * Reads the choice out of torrent flags, ignoring every other bit.
     *
     * @param flags torrent flags, such as {@code TorrentHandle.flags()} or
     *              {@code AddTorrentParams.flags()}
     * @return the matching choice, {@link #AUTO} when neither flag is set
     */
    public static PeerNetworks fromFlags(torrent_flags_t flags) {
        return of(TorrentFlags.has(flags, TorrentFlags.ALLOW_I2P_PEERS),
                TorrentFlags.has(flags, TorrentFlags.ALLOW_CLEARNET_PEERS));
    }

    /**
     * The choice for a pair of flag values.
     *
     * @param i2p      whether {@link TorrentFlags#ALLOW_I2P_PEERS} is set
     * @param clearnet whether {@link TorrentFlags#ALLOW_CLEARNET_PEERS} is set
     * @return the matching choice
     */
    public static PeerNetworks of(boolean i2p, boolean clearnet) {
        if (i2p) {
            return clearnet ? MIXED : I2P_ONLY;
        }
        return clearnet ? CLEARNET_ONLY : AUTO;
    }

    /**
     * {@code flags} with the peer network bits replaced by this choice and every other bit kept.
     *
     * @param flags torrent flags to start from, not modified
     * @return a new set of flags
     */
    public torrent_flags_t applyTo(torrent_flags_t flags) {
        torrent_flags_t mask = TorrentFlags.ALLOW_I2P_PEERS.or_(TorrentFlags.ALLOW_CLEARNET_PEERS);
        return flags.and_(mask.inv()).or_(flags());
    }
}
