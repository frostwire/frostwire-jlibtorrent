package com.frostwire.jlibtorrent.alerts;

import com.frostwire.jlibtorrent.swig.alert;
import com.frostwire.jlibtorrent.swig.alert_category_t;

/**
 * An event posted by libtorrent: something that happened in the session, a torrent or a peer.
 * <p>
 * Which alerts are posted depends on the alert mask of the session (the {@code *_NOTIFICATION} categories below). Each alert is one of the {@link AlertType} kinds and is a typed subclass such as {@code TorrentFinishedAlert}.
 *
 * @param <T> the native alert type this wrapper exposes
 */
public interface Alert<T extends alert> {

    /**
     * Gives access to the native libtorrent alert this wraps.
     *
     * @return the underlying native alert
     */
    T swig();

    /**
     * Enables alerts that report an error. This includes:
     * <ul><li>tracker errors</li><li>tracker warnings</li><li>file errors</li><li>resume data failures</li><li>web seed errors</li><li>.torrent files errors</li><li>listen socket errors</li><li>port mapping errors</li></ul>
     * <!-- libtorrent:alert_category::error -->
     */
    alert_category_t ERROR_NOTIFICATION = alert.error_notification;
    /**
     * Enables alerts when peers send invalid requests, get banned or snubbed.
     * <!-- libtorrent:alert_category::peer -->
     */
    alert_category_t PEER_NOTIFICATION = alert.peer_notification;
    /**
     * Enables alerts for port mapping events. For NAT-PMP and UPnP.
     * <!-- libtorrent:alert_category::port_mapping -->
     */
    alert_category_t PORT_MAPPING_NOTIFICATION = alert.port_mapping_notification;
    /**
     * Enables alerts for events related to the storage. File errors and synchronization events for moving the storage, renaming files etc.
     * <!-- libtorrent:alert_category::storage -->
     */
    alert_category_t STORAGE_NOTIFICATION = alert.storage_notification;
    /**
     * Enables all tracker events. Includes announcing to trackers, receiving responses, warnings and errors.
     * <!-- libtorrent:alert_category::tracker -->
     */
    alert_category_t TRACKER_NOTIFICATION = alert.tracker_notification;
    /**
     * Low level alerts for when peers are connected and disconnected.
     * <!-- libtorrent:alert_category::connect -->
     */
    alert_category_t CONNECT_NOTIFICATION = alert.connect_notification;
    /**
     * Enables alerts for when a torrent or the session changes state.
     * <!-- libtorrent:alert_category::status -->
     */
    alert_category_t STATUS_NOTIFICATION = alert.status_notification;
    /**
     * Alerts when a peer is blocked by the ip blocker or port blocker.
     * <!-- libtorrent:alert_category::ip_block -->
     */
    alert_category_t IP_BLOCK_NOTIFICATION = alert.ip_block_notification;
    /**
     * Alerts when some limit is reached that might limit the download or upload rate.
     * <!-- libtorrent:alert_category::performance_warning -->
     */
    alert_category_t PERFORMANCE_WARNING = alert.performance_warning;
    /**
     * Alerts on events in the DHT node. For incoming searches or bootstrapping being done etc.
     * <!-- libtorrent:alert_category::dht -->
     */
    alert_category_t DHT_NOTIFICATION = alert.dht_notification;
    /**
     * Enables debug logging alerts. These are available unless libtorrent was built with logging disabled (<code>TORRENT_DISABLE_LOGGING</code>). The alerts being posted are log_alert and are session wide.
     * <!-- libtorrent:alert_category::session_log -->
     */
    alert_category_t SESSION_LOG_NOTIFICATION = alert.session_log_notification;
    /**
     * Enables debug logging alerts for torrents. These are available unless libtorrent was built with logging disabled (<code>TORRENT_DISABLE_LOGGING</code>). The alerts being posted are torrent_log_alert and are torrent wide debug events.
     * <!-- libtorrent:alert_category::torrent_log -->
     */
    alert_category_t TORRENT_LOG_NOTIFICATION = alert.torrent_log_notification;
    /**
     * Enables debug logging alerts for peers. These are available unless libtorrent was built with logging disabled (<code>TORRENT_DISABLE_LOGGING</code>). The alerts being posted are peer_log_alert and low-level peer events and messages.
     * <!-- libtorrent:alert_category::peer_log -->
     */
    alert_category_t PEER_LOG_NOTIFICATION = alert.peer_log_notification;
    /**
     * enables the incoming_request_alert.
     * <!-- libtorrent:alert_category::incoming_request -->
     */
    alert_category_t INCOMING_REQUEST_NOTIFICATION = alert.incoming_request_notification;
    /**
     * enables dht_log_alert, debug logging for the DHT
     * <!-- libtorrent:alert_category::dht_log -->
     */
    alert_category_t DHT_LOG_NOTIFICATION = alert.dht_log_notification;
    /**
     * enable events from pure dht operations not related to torrents
     * <!-- libtorrent:alert_category::dht_operation -->
     */
    alert_category_t DHT_OPERATION_NOTIFICATION = alert.dht_operation_notification;
    /**
     * enables port mapping log events. This log is useful for debugging the UPnP or NAT-PMP implementation
     * <!-- libtorrent:alert_category::port_mapping_log -->
     */
    alert_category_t PORT_MAPPING_LOG_NOTIFICATION = alert.port_mapping_log_notification;
    /**
     * enables verbose logging from the piece picker.
     * <!-- libtorrent:alert_category::picker_log -->
     */
    alert_category_t PICKER_LOG_NOTIFICATION = alert.picker_log_notification;
    /**
     * alerts when files complete downloading
     * <!-- libtorrent:alert_category::file_progress -->
     */
    alert_category_t FILE_PROGRESS_NOTIFICATION = alert.file_progress_notification;
    /**
     * alerts when pieces complete downloading or fail hash check
     * <!-- libtorrent:alert_category::piece_progress -->
     */
    alert_category_t PIECE_PROGRESS_NOTIFICATION = alert.piece_progress_notification;
    /**
     * alerts when we upload blocks to other peers
     * <!-- libtorrent:alert_category::upload -->
     */
    alert_category_t UPLOAD_NOTIFICATION = alert.upload_notification;
    /**
     * alerts on individual blocks being requested, downloading, finished, rejected, time-out and cancelled. This is likely to post alerts at a high rate.
     * <!-- libtorrent:alert_category::block_progress -->
     */
    alert_category_t BLOCK_PROGRESS_NOTIFICATION = alert.block_progress_notification;
    /**
     * The full bitmask, representing all available categories.
     * <p>since the enum is signed, make sure this isn't interpreted as -1. For instance, boost.python does that and fails when assigning it to an unsigned parameter.
     * <!-- libtorrent:alert_category::all -->
     */
    alert_category_t ALL_CATEGORIES = alert.all_categories;

    /**
     * A timestamp is automatically created in the constructor (in milliseconds).
     *
     * @return the timestamp
     */
    long timestamp();

    // returns an integer that is unique to this alert type. It can be
    // compared against a specific alert by querying a static constant called ``alert_type``
    // in the alert. It can be used to determine the run-time type of an alert* in
    // order to cast to that alert type and access specific members.
    //
    // e.g:
    //
    // .. code:: c++
    //
    //	std::vector<alert*> alerts;
    //	ses.pop_alerts(&alerts);
    //	for (alert* i : alerts) {
    //		switch (a->type()) {
    //
    //			case read_piece_alert::alert_type:
    //			{
    //				read_piece_alert* p = (read_piece_alert*)a;
    //				if (p->ec) {
    //					// read_piece failed
    //					break;
    //				}
    //				// use p
    //				break;
    //			}
    //			case file_renamed_alert::alert_type:
    //			{
    //				// etc...
    //			}
    //		}
    //	}
    /**
     * The kind of this alert.
     *
     * @return the alert type
     */
    AlertType type();

    /**
     * Returns a string literal describing the type of the alert. It does
     * not include any information that might be bundled with the alert.
     *
     * @return a string literal describing the type of the alert
     */
    String what();

    /**
     * Generate a string describing the alert and the information bundled
     * with it. This is mainly intended for debug and development use. It is not suitable
     * to use this for applications that may be localized. Instead, handle each alert
     * type individually and extract and render the information from the alert depending
     * on the locale.
     *
     * @return the description of the alert, meant for logging and not for parsing
     */
    String message();

    /**
     * Returns a bitmask specifying which categories this alert belong to.
     *
     * @return the alert category
     */
    alert_category_t category();
}
