package com.frostwire.jlibtorrent.alerts;

import com.frostwire.jlibtorrent.swig.close_reason_t;

import java.util.HashMap;
import java.util.Map;

/**
 * These are all the reasons to disconnect a peer
 * all reasons caused by the peer sending unexpected data.
 *
 * @author gubatron
 * @author aldenml
 */
public enum CloseReason {

    /**
     * No reason specified. Generic close.
     */
    NONE(close_reason_t.none.swigValue()),

    /**
     * We're already connected to.
     */
    DUPLICATE_PEER_ID(close_reason_t.duplicate_peer_id.swigValue()),

    /**
     * This torrent has been removed, paused or stopped from this client.
     */
    TORRENT_REMOVED(close_reason_t.torrent_removed.swigValue()),

    /**
     * Client failed to allocate necessary memory for this peer connection.
     */
    NO_MEMORY(close_reason_t.no_memory.swigValue()),

    /**
     * The source port of this peer is blocked.
     */
    PORT_BLOCKED(close_reason_t.port_blocked.swigValue()),

    /**
     * The source IP has been blocked.
     */
    BLOCKED(close_reason_t.blocked.swigValue()),

    /**
     * Both ends of the connection are upload-only. Staying connected would
     * be redundant.
     */
    UPLOAD_TO_UPLOAD(close_reason_t.upload_to_upload.swigValue()),

    /**
     * Connection was closed because the other end is upload only and does
     * not have any pieces we're interested in.
     */
    NOT_INTERESTED_UPLOAD_ONLY(close_reason_t.not_interested_upload_only.swigValue()),

    /**
     * Peer connection timed out (generic timeout).
     */
    TIMEOUT(close_reason_t.timeout.swigValue()),

    /**
     * The peers have not been interested in each other for a very long time.
     * disconnect.
     */
    TIMED_OUT_INTEREST(close_reason_t.timed_out_interest.swigValue()),

    /**
     * The peer has not sent any message in a long time.
     */
    TIMED_OUT_ACTIVITY(close_reason_t.timed_out_activity.swigValue()),

    /**
     * The peer did not complete the handshake in too long.
     */
    TIMED_OUT_HANDSHAKE(close_reason_t.timed_out_handshake.swigValue()),

    /**
     * The peer sent an interested message, but did not send a request
     * after a very long time after being unchoked.
     */
    TIMED_OUT_REQUEST(close_reason_t.timed_out_request.swigValue()),

    /**
     * The encryption mode is blocked.
     */
    PROTOCOL_BLOCKED(close_reason_t.protocol_blocked.swigValue()),

    /**
     * The peer was disconnected in the hopes of finding a better peer
     * in the swarm.
     */
    PEER_CHURN(close_reason_t.peer_churn.swigValue()),

    /**
     * We have too many peers connected.
     */
    TOO_MANY_CONNECTIONS(close_reason_t.too_many_connections.swigValue()),

    /**
     * We have too many file-descriptors open.
     */
    TOO_MANY_FILES(close_reason_t.too_many_files.swigValue()),

    /**
     * The encryption handshake failed.
     */
    ENCRYPTION_ERROR(close_reason_t.encryption_error.swigValue()),

    /**
     * The info hash sent as part of the handshake was not what we expected.
     */
    INVALID_INFO_HASH(close_reason_t.invalid_info_hash.swigValue()),

    /**
     * The connection is to ourselves: the peer id in the handshake is our own.
     */
    SELF_CONNECTION(close_reason_t.self_connection.swigValue()),

    /**
     * The metadata received matched the info-hash, but failed to parse.
     * this is either someone finding a SHA1 collision, or the author of
     * the magnet link creating it from an invalid torrent.
     */
    INVALID_METADATA(close_reason_t.invalid_metadata.swigValue()),

    /**
     * The advertised metadata size.
     */
    METADATA_TOO_BIG(close_reason_t.metadata_too_big.swigValue()),

    /**
     * The peer sent a BitTorrent message larger than the maximum libtorrent accepts.
     */
    MESSAGE_TOO_BIG(close_reason_t.message_too_big.swigValue()),

    /**
     * The peer sent a message with an id libtorrent does not know.
     */
    INVALID_MESSAGE_ID(close_reason_t.invalid_message_id.swigValue()),

    /**
     * The peer sent a malformed BitTorrent message.
     */
    INVALID_MESSAGE(close_reason_t.invalid_message.swigValue()),

    /**
     * The peer sent a malformed {@code piece} message, a BitTorrent protocol violation.
     */
    INVALID_PIECE_MESSAGE(close_reason_t.invalid_piece_message.swigValue()),

    /**
     * The peer sent a malformed {@code have} message, a BitTorrent protocol violation.
     */
    INVALID_HAVE_MESSAGE(close_reason_t.invalid_have_message.swigValue()),

    /**
     * The peer sent a malformed {@code bitfield} message, a BitTorrent protocol violation.
     */
    INVALID_BITFIELD_MESSAGE(close_reason_t.invalid_bitfield_message.swigValue()),

    /**
     * The peer sent a malformed {@code choke} message, a BitTorrent protocol violation.
     */
    INVALID_CHOKE_MESSAGE(close_reason_t.invalid_choke_message.swigValue()),

    /**
     * The peer sent a malformed {@code unchoke} message, a BitTorrent protocol violation.
     */
    INVALID_UNCHOKE_MESSAGE(close_reason_t.invalid_unchoke_message.swigValue()),

    /**
     * The peer sent a malformed {@code interested} message, a BitTorrent protocol violation.
     */
    INVALID_INTERESTED_MESSAGE(close_reason_t.invalid_interested_message.swigValue()),

    /**
     * The peer sent a malformed {@code not interested} message, a BitTorrent protocol violation.
     */
    INVALID_NOT_INTERESTED_MESSAGE(close_reason_t.invalid_not_interested_message.swigValue()),

    /**
     * The peer sent a malformed {@code request} message, a BitTorrent protocol violation.
     */
    INVALID_REQUEST_MESSAGE(close_reason_t.invalid_request_message.swigValue()),

    /**
     * The peer sent a malformed {@code reject} message, a BitTorrent protocol violation.
     */
    INVALID_REJECT_MESSAGE(close_reason_t.invalid_reject_message.swigValue()),

    /**
     * The peer sent a malformed {@code allow fast} message, a BitTorrent protocol violation.
     */
    INVALID_ALLOW_FAST_MESSAGE(close_reason_t.invalid_allow_fast_message.swigValue()),

    /**
     * The peer sent a malformed extension protocol (BEP 10) message. (The constant name is missing its first letter for historical reasons.)
     */
    NVALID_EXTENDED_MESSAGE(close_reason_t.invalid_extended_message.swigValue()),

    /**
     * The peer sent a malformed {@code cancel} message, a BitTorrent protocol violation.
     */
    INVALID_CANCEL_MESSAGE(close_reason_t.invalid_cancel_message.swigValue()),

    /**
     * The peer sent a malformed DHT port message.
     */
    INVALID_DHT_PORT_MESSAGE(close_reason_t.invalid_dht_port_message.swigValue()),

    /**
     * The peer sent a malformed {@code suggest} message, a BitTorrent protocol violation.
     */
    INVALID_SUGGEST_MESSAGE(close_reason_t.invalid_suggest_message.swigValue()),

    /**
     * The peer sent a malformed {@code have all} message, a BitTorrent protocol violation.
     */
    INVALID_HAVE_ALL_MESSAGE(close_reason_t.invalid_have_all_message.swigValue()),

    /**
     * The peer sent a malformed {@code dont have} message, a BitTorrent protocol violation.
     */
    INVALID_DONT_HAVE_MESSAGE(close_reason_t.invalid_dont_have_message.swigValue()),

    /**
     * The peer sent a malformed {@code have none} message, a BitTorrent protocol violation.
     */
    INVALID_HAVE_NONE_MESSAGE(close_reason_t.invalid_have_none_message.swigValue()),

    /**
     * The peer sent a malformed peer exchange (BEP 11) message.
     */
    INVALID_PEX_MESSAGE(close_reason_t.invalid_pex_message.swigValue()),

    /**
     * The peer sent a malformed metadata (BEP 9) request message.
     */
    INVALID_METADATA_REQUEST_MESSAGE(close_reason_t.invalid_metadata_request_message.swigValue()),

    /**
     * The peer sent a malformed metadata (BEP 9) message.
     */
    INVALID_METADATA_MESSAGE(close_reason_t.invalid_metadata_message.swigValue()),

    /**
     * The peer sent a metadata (BEP 9) piece with an invalid offset.
     */
    INVALID_METADATA_OFFSET(close_reason_t.invalid_metadata_offset.swigValue()),

    /**
     * The peer sent a request while being choked.
     */
    REQUEST_WHEN_CHOKED(close_reason_t.request_when_choked.swigValue()),

    /**
     * The peer sent corrupt data.
     */
    CORRUPT_PIECES(close_reason_t.corrupt_pieces.swigValue()),

    /**
     * The peer sent a peer exchange (BEP 11) message larger than libtorrent accepts.
     */
    PEX_MESSAGE_TOO_BIG(close_reason_t.pex_message_too_big.swigValue()),

    /**
     * The peer sends peer exchange (BEP 11) messages more often than allowed.
     */
    PEX_TOO_FREQUENT(close_reason_t.pex_too_frequent.swigValue()),

    /**
     * A native value jlibtorrent does not know, for example one added by a newer libtorrent.
     */
    UNKNOWN(-1);

    CloseReason(int swigValue) {
        this.swigValue = swigValue;
    }

    private final int swigValue;

    /**
     * The native libtorrent numeric value of this constant.
     *
     * @return the native value
     */
    public int swig() {
        return swigValue;
    }

    private static final Map<Integer, CloseReason> SWIG_TO_CLOSE_REASON = buildMap();

    private static Map<Integer, CloseReason> buildMap() {
        Map<Integer, CloseReason> map = new HashMap<>();
        for (CloseReason r : values()) {
            map.put(r.swig(), r);
        }
        return map;
    }

    /**
     * Converted method, it's public in order to be used in other
     * internal packages.
     *
     * @param swigValue the native value
     * @return the enum value, {@link #UNKNOWN} if there is no such native value
     */
    public static CloseReason fromSwig(int swigValue) {
        CloseReason r = SWIG_TO_CLOSE_REASON.get(swigValue);
        return r != null ? r : UNKNOWN;
    }
}
