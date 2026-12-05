package com.frostwire.jlibtorrent.alerts;

import com.frostwire.jlibtorrent.swig.*;

/**
 * Every kind of alert libtorrent can post. Each constant has a typed alert class with the same name and a {@code Alert} suffix, such as {@link TorrentFinishedAlert} for {@link #TORRENT_FINISHED}.
 * @author gubatron
 * @author aldenml
 */
public enum AlertType {

    /**
     * This alert is generated when a torrent switches from being a downloader to a seed. It will only be generated once per torrent. It contains a torrent_handle to the torrent in question.
     * <!-- libtorrent:torrent_finished_alert -->
     *
     * @see TorrentFinishedAlert
     */
    TORRENT_FINISHED(torrent_finished_alert.alert_type),
    /**
     * The <code>torrent_removed_alert</code> is posted whenever a torrent is removed. Since the torrent handle in its base class will usually be invalid (since the torrent is already removed) it has the info hash as a member, to identify it. It's posted when the <code>alert_category::status</code> bit is set in the alert_mask.
     * <!-- libtorrent:torrent_removed_alert -->
     *
     * @see TorrentRemovedAlert
     */
    TORRENT_REMOVED(torrent_removed_alert.alert_type),
    /**
     * This alert is generated when a request to delete the files of a torrent complete.
     * <!-- libtorrent:torrent_deleted_alert -->
     *
     * @see TorrentDeletedAlert
     */
    TORRENT_DELETED(torrent_deleted_alert.alert_type),
    /**
     * This alert is generated as a response to a <code>torrent_handle::pause</code> request. It is generated once all disk IO is complete and the files in the torrent have been closed. This is useful for synchronizing with the disk.
     * <!-- libtorrent:torrent_paused_alert -->
     *
     * @see TorrentPausedAlert
     */
    TORRENT_PAUSED(torrent_paused_alert.alert_type),
    /**
     * This alert is generated as a response to a torrent_handle::resume() request. It is generated when a torrent goes from a paused state to an active state.
     * <!-- libtorrent:torrent_resumed_alert -->
     *
     * @see TorrentResumedAlert
     */
    TORRENT_RESUMED(torrent_resumed_alert.alert_type),
    /**
     * This alert is posted when a torrent completes checking. i.e. when it transitions out of the <code>checking files</code> state into a state where it is ready to start downloading
     * <!-- libtorrent:torrent_checked_alert -->
     *
     * @see TorrentCheckedAlert
     */
    TORRENT_CHECKED(torrent_checked_alert.alert_type),
    /**
     * This is posted whenever a torrent is transitioned into the error state. If the error code is duplicate_torrent (error_code_enum) error, it suggests two magnet links ended up resolving to the same hybrid torrent. For more details, see BitTorrent-v2-torrents_.
     * <!-- libtorrent:torrent_error_alert -->
     *
     * @see TorrentErrorAlert
     */
    TORRENT_ERROR(torrent_error_alert.alert_type),
    /**
     * This is always posted for SSL torrents. This is a reminder to the client that the torrent won't work unless torrent_handle::set_ssl_certificate() is called with a valid certificate. Valid certificates MUST be signed by the SSL certificate in the .torrent file.
     * <!-- libtorrent:torrent_need_cert_alert -->
     *
     * @see TorrentNeedCertAlert
     */
    TORRENT_NEED_CERT(torrent_need_cert_alert.alert_type),
    /**
     * The incoming connection alert is posted every time we successfully accept an incoming connection, through any mean. The most straight-forward ways of accepting incoming connections are through the TCP listen socket and the UDP listen socket for uTP sockets. However, connections may also be accepted through a Socks5 or i2p listen socket, or via an SSL listen socket.
     * <!-- libtorrent:incoming_connection_alert -->
     *
     * @see IncomingConnectionAlert
     */
    INCOMING_CONNECTION(incoming_connection_alert.alert_type),
    /**
     * This alert is always posted when a torrent was attempted to be added and contains the return status of the add operation. The torrent handle of the new torrent can be found as the <code>handle</code> member in the base class. If adding the torrent failed, <code>error</code> contains the error code.
     * <!-- libtorrent:add_torrent_alert -->
     *
     * @see AddTorrentAlert
     */
    ADD_TORRENT(add_torrent_alert.alert_type),
    /**
     * This alert is generated as a response to a <code>torrent_handle::save_resume_data</code> request. It is generated once the disk IO thread is done writing the state for this torrent.
     * <!-- libtorrent:save_resume_data_alert -->
     *
     * @see SaveResumeDataAlert
     */
    SAVE_RESUME_DATA(save_resume_data_alert.alert_type),
    /**
     * This alert is generated when a fast resume file has been passed to add_torrent() but the files on disk did not match the fast resume file. The error_code explains the reason why the resume file was rejected.
     * <!-- libtorrent:fastresume_rejected_alert -->
     *
     * @see FastresumeRejectedAlert
     */
    FASTRESUME_REJECTED(fastresume_rejected_alert.alert_type),
    /**
     * This alert is generated when a block request receives a response.
     * <!-- libtorrent:block_finished_alert -->
     *
     * @see BlockFinishedAlert
     */
    BLOCK_FINISHED(block_finished_alert.alert_type),
    /**
     * This alert is generated when the metadata has been completely received and the torrent can start downloading. It is not generated on torrents that are started with metadata, but only those that needs to download it from peers (via ut_metadata).
     * <!-- libtorrent:metadata_received_alert -->
     *
     * @see MetadataReceivedAlert
     */
    METADATA_RECEIVED(metadata_received_alert.alert_type),
    /**
     * This alert is generated when the metadata has been completely received and the info-hash failed to match it. i.e. the metadata that was received was corrupt. libtorrent will automatically retry to fetch it in this case. This is only relevant when running a torrent-less download, with the metadata extension provided by libtorrent.
     * <!-- libtorrent:metadata_failed_alert -->
     *
     * @see MetadataFailedAlert
     */
    METADATA_FAILED(metadata_failed_alert.alert_type),
    /**
     * This is posted whenever an individual file completes its download. i.e. All pieces overlapping this file have passed their hash check.
     * <!-- libtorrent:file_completed_alert -->
     *
     * @see FileCompletedAlert
     */
    FILE_COMPLETED(file_completed_alert.alert_type),
    /**
     * This is posted as a response to a torrent_handle::rename_file() call, if the rename operation succeeds.
     * <!-- libtorrent:file_renamed_alert -->
     *
     * @see FileRenamedAlert
     */
    FILE_RENAMED(file_renamed_alert.alert_type),
    /**
     * This is posted as a response to a torrent_handle::rename_file() call, if the rename operation failed.
     * <!-- libtorrent:file_rename_failed_alert -->
     *
     * @see FileRenameFailedAlert
     */
    FILE_RENAME_FAILED(file_rename_failed_alert.alert_type),
    /**
     * If the storage fails to read or write files that it needs access to, this alert is generated and the torrent is paused.
     * <!-- libtorrent:file_error_alert -->
     *
     * @see FileErrorAlert
     */
    FILE_ERROR(file_error_alert.alert_type),
    /**
     * This alert is generated when a finished piece fails its hash check. You can get the handle to the torrent which got the failed piece and the index of the piece itself from the alert.
     * <!-- libtorrent:hash_failed_alert -->
     *
     * @see HashFailedAlert
     */
    HASH_FAILED(hash_failed_alert.alert_type),
    /**
     * This alert is generated when a NAT router was successfully found and a port was successfully mapped on it. On a NAT:ed network with a NAT-PMP capable router, this is typically generated once when mapping the TCP port and, if DHT is enabled, when the UDP port is mapped.
     * <!-- libtorrent:portmap_alert -->
     *
     * @see PortmapAlert
     */
    PORTMAP(portmap_alert.alert_type),
    /**
     * This alert is generated when a NAT router was successfully found but some part of the port mapping request failed. It contains a text message that may help the user figure out what is wrong. This alert is not generated in case it appears the client is not running on a NAT:ed network or if it appears there is no NAT router that can be remote controlled to add port mappings.
     * <!-- libtorrent:portmap_error_alert -->
     *
     * @see PortmapErrorAlert
     */
    PORTMAP_ERROR(portmap_error_alert.alert_type),
    /**
     * This alert is generated to log informational events related to either UPnP or NAT-PMP. They contain a log line and the type (0 = NAT-PMP and 1 = UPnP). Displaying these messages to an end user is only useful for debugging the UPnP or NAT-PMP implementation. This alert is only posted if the alert_category::port_mapping_log flag is enabled in the alert mask.
     * <!-- libtorrent:portmap_log_alert -->
     *
     * @see PortmapLogAlert
     */
    PORTMAP_LOG(portmap_log_alert.alert_type),
    /**
     * This alert is generated each time a tracker announce is sent (or attempted to be sent). There are no extra data members in this alert. The url can be found in the base class however.
     * <!-- libtorrent:tracker_announce_alert -->
     *
     * @see TrackerAnnounceAlert
     */
    TRACKER_ANNOUNCE(tracker_announce_alert.alert_type),
    /**
     * This alert is only for informational purpose. It is generated when a tracker announce succeeds. It is generated regardless what kind of tracker was used, be it UDP, HTTP or the DHT.
     * <!-- libtorrent:tracker_reply_alert -->
     *
     * @see TrackerReplyAlert
     */
    TRACKER_REPLY(tracker_reply_alert.alert_type),
    /**
     * This alert is triggered if the tracker reply contains a warning field. Usually this means that the tracker announce was successful, but the tracker has a message to the client.
     * <!-- libtorrent:tracker_warning_alert -->
     *
     * @see TrackerWarningAlert
     */
    TRACKER_WARNING(tracker_warning_alert.alert_type),
    /**
     * This alert is generated on tracker time outs, premature disconnects, invalid response or a HTTP response other than "200 OK". From the alert you can get the handle to the torrent the tracker belongs to.
     * <!-- libtorrent:tracker_error_alert -->
     *
     * @see TrackerErrorAlert
     */
    TRACKER_ERROR(tracker_error_alert.alert_type),
    /**
     * This alert is posted when the asynchronous read operation initiated by a call to torrent_handle::read_piece() is completed. If the read failed, the torrent is paused and an error state is set and the buffer member of the alert is 0. If successful, <code>buffer</code> points to a buffer containing all the data of the piece. <code>piece</code> is the piece index that was read. <code>size</code> is the number of bytes that was read.
     * <!-- libtorrent:read_piece_alert -->
     *
     * @see ReadPieceAlert
     */
    READ_PIECE(read_piece_alert.alert_type),
    /**
     * Generated whenever a torrent changes its state.
     * <!-- libtorrent:state_changed_alert -->
     *
     * @see StateChangedAlert
     */
    STATE_CHANGED(state_changed_alert.alert_type),
    /**
     * This alert is generated each time the DHT receives peers from a node. <code>num_peers</code> is the number of peers we received in this packet. Typically these packets are received from multiple DHT nodes, and so the alerts are typically generated a few at a time.
     * <!-- libtorrent:dht_reply_alert -->
     *
     * @see DhtReplyAlert
     */
    DHT_REPLY(dht_reply_alert.alert_type),
    /**
     * This alert is posted when the initial DHT bootstrap is done.
     * <!-- libtorrent:dht_bootstrap_alert -->
     *
     * @see DhtBootstrapAlert
     */
    DHT_BOOTSTRAP(dht_bootstrap_alert.alert_type),
    /**
     * This alert is generated when a DHT node sends a <code>get_peers</code> message to our DHT node. It belongs to the <code>alert_category::dht</code> category.
     * <!-- libtorrent:dht_get_peers_alert -->
     *
     * @see DhtGetPeersAlert
     */
    DHT_GET_PEERS(dht_get_peers_alert.alert_type),
    /**
     * Whenever libtorrent learns about the machines external IP, this alert is generated. The external IP address can be acquired from the tracker (if it supports that) or from peers that supports the extension protocol. The address can be accessed through the <code>external_address</code> member.
     * <!-- libtorrent:external_ip_alert -->
     *
     * @see ExternalIpAlert
     */
    EXTERNAL_IP(external_ip_alert.alert_type),
    /**
     * This alert is posted when the listen port succeeds to be opened on a particular interface. <code>address</code> and <code>port</code> is the endpoint that successfully was opened for listening.
     * <!-- libtorrent:listen_succeeded_alert -->
     *
     * @see ListenSucceededAlert
     */
    LISTEN_SUCCEEDED(listen_succeeded_alert.alert_type),
    /**
     * This alert is only posted when requested by the user, by calling session::post_torrent_updates() on the session. It contains the torrent status of all torrents that changed since last time this message was posted. Its category is <code>alert_category::status</code>, but it's not subject to filtering, since it's only manually posted anyway.
     * <!-- libtorrent:state_update_alert -->
     *
     * @see StateUpdateAlert
     */
    STATE_UPDATE(state_update_alert.alert_type),
    /**
     * The session_stats_alert is posted when the user requests session statistics by calling post_session_stats() on the session object. This alert does not have a category, since it's only posted in response to an API call. It is not subject to the alert_mask filter.
     * <!-- libtorrent:session_stats_alert -->
     *
     * @see SessionStatsAlert
     */
    SESSION_STATS(session_stats_alert.alert_type),
    /**
     * This alert is generated when a scrape request succeeds.
     * <!-- libtorrent:scrape_reply_alert -->
     *
     * @see ScrapeReplyAlert
     */
    SCRAPE_REPLY(scrape_reply_alert.alert_type),
    /**
     * If a scrape request fails, this alert is generated. This might be due to the tracker timing out, refusing connection or returning an http response code indicating an error.
     * <!-- libtorrent:scrape_failed_alert -->
     *
     * @see ScrapeFailedAlert
     */
    SCRAPE_FAILED(scrape_failed_alert.alert_type),
    /**
     * This alert is generated when we receive a local service discovery message from a peer for a torrent we're currently participating in.
     * <!-- libtorrent:lsd_peer_alert -->
     *
     * @see LsdPeerAlert
     */
    LSD_PEER(lsd_peer_alert.alert_type),
    /**
     * This alert is posted when an incoming peer connection, or a peer that's about to be added to our peer list, is blocked for some reason. This could be any of:
     * <!-- libtorrent:peer_blocked_alert -->
     *
     * @see PeerBlockedAlert
     */
    PEER_BLOCKED(peer_blocked_alert.alert_type),
    /**
     * This alert is generated when a limit is reached that might have a negative impact on upload or download rate performance.
     * <!-- libtorrent:performance_alert -->
     *
     * @see PerformanceAlert
     */
    PERFORMANCE(performance_alert.alert_type),
    /**
     * this alert is posted every time a piece completes downloading and passes the hash check. This alert derives from torrent_alert which contains the torrent_handle to the torrent the piece belongs to. Note that being downloaded and passing the hash check may happen before the piece is also fully flushed to disk. So torrent_handle::have_piece() may still return false
     * <!-- libtorrent:piece_finished_alert -->
     *
     * @see PieceFinishedAlert
     */
    PIECE_FINISHED(piece_finished_alert.alert_type),
    /**
     * This alert is generated instead of <code>save_resume_data_alert</code> if there was an error generating the resume data. <code>error</code> describes what went wrong.
     * <!-- libtorrent:save_resume_data_failed_alert -->
     *
     * @see SaveResumeDataFailedAlert
     */
    SAVE_RESUME_DATA_FAILED(save_resume_data_failed_alert.alert_type),
    /**
     * The <code>storage_moved_alert</code> is generated when all the disk IO has completed and the files have been moved, as an effect of a call to <code>torrent_handle::move_storage</code>. This is useful to synchronize with the actual disk. The <code>storage_path()</code> member return the new path of the storage.
     * <!-- libtorrent:storage_moved_alert -->
     *
     * @see StorageMovedAlert
     */
    STORAGE_MOVED(storage_moved_alert.alert_type),
    /**
     * This alert is generated when a request to delete the files of a torrent fails. Just removing a torrent from the session cannot fail
     * <!-- libtorrent:torrent_delete_failed_alert -->
     *
     * @see TorrentDeleteFailedAlert
     */
    TORRENT_DELETE_FAILED(torrent_delete_failed_alert.alert_type),
    /**
     * This alert is generated when a HTTP seed name lookup fails.
     * <!-- libtorrent:url_seed_alert -->
     *
     * @see UrlSeedAlert
     */
    URL_SEED(url_seed_alert.alert_type),
    /**
     * This is a debug alert that is generated by an incoming invalid piece request. <code>ip</code> is the address of the peer and the <code>request</code> is the actual incoming request from the peer. See peer_request for more info.
     * <!-- libtorrent:invalid_request_alert -->
     *
     * @see InvalidRequestAlert
     */
    INVALID_REQUEST(invalid_request_alert.alert_type),
    /**
     * This alert is generated when none of the ports, given in the port range, to session can be opened for listening. The <code>listen_interface</code> member is the interface that failed, <code>error</code> is the error code describing the failure.
     * <!-- libtorrent:listen_failed_alert -->
     *
     * @see ListenFailedAlert
     */
    LISTEN_FAILED(listen_failed_alert.alert_type),
    /**
     * This alert is generated when a peer is banned because it has sent too many corrupt pieces to us. <code>ip</code> is the endpoint to the peer that was banned.
     * <!-- libtorrent:peer_ban_alert -->
     *
     * @see PeerBanAlert
     */
    PEER_BAN(peer_ban_alert.alert_type),
    /**
     * This alert is posted every time an incoming peer connection both successfully passes the protocol handshake and is associated with a torrent, or an outgoing peer connection attempt succeeds. For arbitrary incoming connections, see incoming_connection_alert.
     * <!-- libtorrent:peer_connect_alert -->
     *
     * @see PeerConnectAlert
     */
    PEER_CONNECT(peer_connect_alert.alert_type),
    /**
     * This alert is generated when a peer is disconnected for any reason (other than the ones covered by peer_error_alert ).
     * <!-- libtorrent:peer_disconnected_alert -->
     *
     * @see PeerDisconnectedAlert
     */
    PEER_DISCONNECTED(peer_disconnected_alert.alert_type),
    /**
     * This alert is generated when a peer sends invalid data over the peer-peer protocol. The peer will be disconnected, but you get its ip address from the alert, to identify it.
     * <!-- libtorrent:peer_error_alert -->
     *
     * @see PeerErrorAlert
     */
    PEER_ERROR(peer_error_alert.alert_type),
    /**
     * This alert is generated when a peer is snubbed, when it stops sending data when we request it.
     * <!-- libtorrent:peer_snubbed_alert -->
     *
     * @see PeerSnubbedAlert
     */
    PEER_SNUBBED(peer_snubbed_alert.alert_type),
    /**
     * This alert is generated when a peer is un-snubbed. Essentially when it was snubbed for stalling sending data, and now it started sending data again.
     * <!-- libtorrent:peer_unsnubbed_alert -->
     *
     * @see PeerUnsnubbedAlert
     */
    PEER_UNSNUBBED(peer_unsnubbed_alert.alert_type),
    /**
     * This alert is generated when a peer rejects or ignores a piece request.
     * <!-- libtorrent:request_dropped_alert -->
     *
     * @see RequestDroppedAlert
     */
    REQUEST_DROPPED(request_dropped_alert.alert_type),
    /**
     * This alert is posted when there is an error on a UDP socket. The UDP sockets are used for all uTP, DHT and UDP tracker traffic. They are global to the session.
     * <!-- libtorrent:udp_error_alert -->
     *
     * @see UdpErrorAlert
     */
    UDP_ERROR(udp_error_alert.alert_type),
    /**
     * This alert is generated when a block request is sent to a peer.
     * <!-- libtorrent:block_downloading_alert -->
     *
     * @see BlockDownloadingAlert
     */
    BLOCK_DOWNLOADING(block_downloading_alert.alert_type),
    /**
     * This alert is generated when a block request times out.
     * <!-- libtorrent:block_timeout_alert -->
     *
     * @see BlockTimeoutAlert
     */
    BLOCK_TIMEOUT(block_timeout_alert.alert_type),
    /**
     * This alert is posted when the disk cache has been flushed for a specific torrent as a result of a call to torrent_handle::flush_cache(). This alert belongs to the <code>alert_category::storage</code> category, which must be enabled to let this alert through. The alert is also posted when removing a torrent from the session, once the outstanding cache flush is complete and the torrent does no longer have any files open.
     * <!-- libtorrent:cache_flushed_alert -->
     *
     * @see CacheFlushedAlert
     */
    CACHE_FLUSHED(cache_flushed_alert.alert_type),
    /**
     * This alert is generated when a DHT node announces to an info-hash on our DHT node. It belongs to the <code>alert_category::dht</code> category.
     * <!-- libtorrent:dht_announce_alert -->
     *
     * @see DhtAnnounceAlert
     */
    DHT_ANNOUNCE(dht_announce_alert.alert_type),
    /**
     * The <code>storage_moved_failed_alert</code> is generated when an attempt to move the storage, via torrent_handle::move_storage(), fails.
     * <!-- libtorrent:storage_moved_failed_alert -->
     *
     * @see StorageMovedFailedAlert
     */
    STORAGE_MOVED_FAILED(storage_moved_failed_alert.alert_type),
    /**
     * This alert is posted whenever a tracker responds with a <code>trackerid</code>. The tracker ID is like a cookie. libtorrent will store the tracker ID for this tracker and repeat it in subsequent announces.
     * <!-- libtorrent:trackerid_alert -->
     *
     * @see TrackeridAlert
     */
    TRACKERID(trackerid_alert.alert_type),
    /**
     * This alert is generated when a block is received that was not requested or whose request timed out.
     * <!-- libtorrent:unwanted_block_alert -->
     *
     * @see UnwantedBlockAlert
     */
    UNWANTED_BLOCK(unwanted_block_alert.alert_type),
    /**
     * posted when something fails in the DHT. This is not necessarily a fatal error, but it could prevent proper operation
     * <!-- libtorrent:dht_error_alert -->
     *
     * @see DhtErrorAlert
     */
    DHT_ERROR(dht_error_alert.alert_type),
    /**
     * this is posted when a DHT put operation completes. This is useful if the client is waiting for a put to complete before shutting down for instance.
     * <!-- libtorrent:dht_put_alert -->
     *
     * @see DhtPutAlert
     */
    DHT_PUT(dht_put_alert.alert_type),
    /**
     * this alert is posted as a response to a call to session::get_item(), specifically the overload for looking up mutable items in the DHT.
     * <!-- libtorrent:dht_mutable_item_alert -->
     *
     * @see DhtMutableItemAlert
     */
    DHT_MUTABLE_ITEM(dht_mutable_item_alert.alert_type),
    /**
     * this alert is posted as a response to a call to session::get_item(), specifically the overload for looking up immutable items in the DHT.
     * <!-- libtorrent:dht_immutable_item_alert -->
     *
     * @see DhtImmutableItemAlert
     */
    DHT_IMMUTABLE_ITEM(dht_immutable_item_alert.alert_type),
    /**
     * this alert is used to report errors in the i2p SAM connection
     * <!-- libtorrent:i2p_alert -->
     *
     * @see I2pAlert
     */
    I2P(i2p_alert.alert_type),
    /**
     * This alert is generated when we send a get_peers request It belongs to the <code>alert_category::dht</code> category.
     * <!-- libtorrent:dht_outgoing_get_peers_alert -->
     *
     * @see DhtOutgoingGetPeersAlert
     */
    DHT_OUTGOING_GET_PEERS(dht_outgoing_get_peers_alert.alert_type),
    /**
     * This alert is posted by some session wide event. Its main purpose is trouble shooting and debugging. It's not enabled by the default alert mask and is enabled by the <code>alert_category::session_log</code> bit. Furthermore, it's by default disabled as a build configuration.
     * <!-- libtorrent:log_alert -->
     *
     * @see LogAlert
     */
    LOG(log_alert.alert_type),
    /**
     * This alert is posted by torrent wide events. It's meant to be used for trouble shooting and debugging. It's not enabled by the default alert mask and is enabled by the <code>alert_category::torrent_log</code> bit. By default it is disabled as a build configuration.
     * <!-- libtorrent:torrent_log_alert -->
     *
     * @see TorrentLogAlert
     */
    TORRENT_LOG(torrent_log_alert.alert_type),
    /**
     * This alert is posted by events specific to a peer. It's meant to be used for trouble shooting and debugging. It's not enabled by the default alert mask and is enabled by the <code>alert_category::peer_log</code> bit. By default it is disabled as a build configuration.
     * <!-- libtorrent:peer_log_alert -->
     *
     * @see PeerLogAlert
     */
    PEER_LOG(peer_log_alert.alert_type),
    /**
     * posted if the local service discovery socket fails to start properly. it's categorized as <code>alert_category::error</code>.
     * <!-- libtorrent:lsd_error_alert -->
     *
     * @see LsdErrorAlert
     */
    LSD_ERROR(lsd_error_alert.alert_type),
    /**
     * contains current DHT state. Posted in response to session::post_dht_stats().
     * <!-- libtorrent:dht_stats_alert -->
     *
     * @see DhtStatsAlert
     */
    DHT_STATS(dht_stats_alert.alert_type),
    /**
     * posted every time an incoming request from a peer is accepted and queued up for being serviced. This alert is only posted if the alert_category::incoming_request flag is enabled in the alert mask.
     * <!-- libtorrent:incoming_request_alert -->
     *
     * @see IncomingRequestAlert
     */
    INCOMING_REQUEST(incoming_request_alert.alert_type),
    /**
     * debug logging of the DHT when alert_category::dht_log is set in the alert mask.
     * <!-- libtorrent:dht_log_alert -->
     *
     * @see DhtLogAlert
     */
    DHT_LOG(dht_log_alert.alert_type),
    /**
     * This alert is posted every time a DHT message is sent or received. It is only posted if the <code>alert_category::dht_log</code> alert category is enabled. It contains a verbatim copy of the message.
     * <!-- libtorrent:dht_pkt_alert -->
     *
     * @see DhtPktAlert
     */
    DHT_PKT(dht_pkt_alert.alert_type),
    /**
     * Posted when we receive a response to a DHT get_peers request.
     * <!-- libtorrent:dht_get_peers_reply_alert -->
     *
     * @see DhtGetPeersReplyAlert
     */
    DHT_GET_PEERS_REPLY(dht_get_peers_reply_alert.alert_type),
    /**
     * This is posted exactly once for every call to session_handle::dht_direct_request. If the request failed, response() will return a default constructed bdecode_node.
     * <!-- libtorrent:dht_direct_response_alert -->
     *
     * @see DhtDirectResponseAlert
     */
    DHT_DIRECT_RESPONSE(dht_direct_response_alert.alert_type),
    /**
     * this is posted when one or more blocks are picked by the piece picker, assuming the verbose piece picker logging is enabled (see alert_category::picker_log).
     * <!-- libtorrent:picker_log_alert -->
     *
     * @see PickerLogAlert
     */
    PICKER_LOG(picker_log_alert.alert_type),
    /**
     * this alert is posted when the session encounters a serious error, potentially fatal
     * <!-- libtorrent:session_error_alert -->
     *
     * @see SessionErrorAlert
     */
    SESSION_ERROR(session_error_alert.alert_type),
    /**
     * posted in response to a call to session::dht_live_nodes(). It contains the live nodes from the DHT routing table of one of the DHT nodes running locally.
     * <!-- libtorrent:dht_live_nodes_alert -->
     *
     * @see DhtLiveNodesAlert
     */
    DHT_LIVE_NODES(dht_live_nodes_alert.alert_type),
    /**
     * The session_stats_header alert is posted the first time post_session_stats() is called
     * <!-- libtorrent:session_stats_header_alert -->
     *
     * @see SessionStatsHeaderAlert
     */
    SESSION_STATS_HEADER(session_stats_header_alert.alert_type),
    /**
     * posted as a response to a call to session::dht_sample_infohashes() with the information from the DHT response message.
     * <!-- libtorrent:dht_sample_infohashes_alert -->
     *
     * @see DhtSampleInfohashesAlert
     */
    DHT_SAMPLE_INFOHASHES(dht_sample_infohashes_alert.alert_type),
    /**
     * This alert is posted when a block intended to be sent to a peer is placed in the send buffer. Note that if the connection is closed before the send buffer is sent, the alert may be posted without the bytes having been sent to the peer. It belongs to the <code>alert_category::upload</code> category.
     * <!-- libtorrent:block_uploaded_alert -->
     *
     * @see BlockUploadedAlert
     */
    BLOCK_UPLOADED(block_uploaded_alert.alert_type),
    /**
     * this alert is posted to indicate to the client that some alerts were dropped. Dropped meaning that the alert failed to be delivered to the client. The most common cause of such failure is that the internal alert queue grew too big (controlled by alert_queue_size).
     * <!-- libtorrent:alerts_dropped_alert -->
     *
     * @see AlertsDroppedAlert
     */
    ALERTS_DROPPED(alerts_dropped_alert.alert_type),
    /**
     * this alert is posted with SOCKS5 related errors, when a SOCKS5 proxy is configured. It's enabled with the alert_category::error alert category.
     * <!-- libtorrent:socks5_alert -->
     *
     * @see Socks5Alert
     */
    SOCKS5_ALERT(socks5_alert.alert_type),
    /**
     * posted when a prioritize_files() or file_priority() update of the file priorities complete, which requires a round-trip to the disk thread.
     * <!-- libtorrent:file_prio_alert -->
     *
     * @see FilePrioAlert
     */
    FILE_PRIO(file_prio_alert.alert_type),
    /**
     * this alert may be posted when the initial checking of resume data and files on disk (just existence, not piece hashes) completes. If a file belonging to the torrent is found on disk, but is larger than the file in the torrent, that's when this alert is posted. the client may want to call truncate_files() in that case, or perhaps interpret it as a sign that some other file is in the way, that shouldn't be overwritten. If files in the torrent have been renamed, pass a filenames view (built from torrent_handle::get_renamed_files()) rather than the torrent_info's file_storage directly, to truncate the files at their current on-disk paths.
     * <!-- libtorrent:oversized_file_alert -->
     *
     * @see OversizedFileAlert
     */
    OVERSIZED_FILE(oversized_file_alert.alert_type),
    /**
     * this alert is posted when two separate torrents (magnet links) resolve to the same torrent, thus causing the same torrent being added twice. In that case, both torrents enter an error state with <code>duplicate_torrent</code> as the error code. This alert is posted containing the metadata. For more information, see BitTorrent-v2-torrents_. The torrent this alert originated from was the one that downloaded the metadata (i.e. the `handle` member from the torrent_alert base class).
     * <!-- libtorrent:torrent_conflict_alert -->
     *
     * @see TorrentConflictAlert
     */
    TORRENT_CONFLICT(torrent_conflict_alert.alert_type),
    /**
     * posted when torrent_handle::post_peer_info() is called
     * <!-- libtorrent:peer_info_alert -->
     *
     * @see PeerInfoAlert
     */
    PEER_INFO(peer_info_alert.alert_type),
    /**
     * posted when torrent_handle::post_file_progress() is called
     * <!-- libtorrent:file_progress_alert -->
     *
     * @see FileProgressAlert
     */
    FILE_PROGRESS(file_progress_alert.alert_type),
    /**
     * posted when torrent_handle::post_download_queue() is called
     * <!-- libtorrent:piece_info_alert -->
     *
     * @see PieceInfoAlert
     */
    PIECE_INFO(piece_info_alert.alert_type),
    /**
     * posted when torrent_handle::post_piece_availability() is called
     * <!-- libtorrent:piece_availability_alert -->
     *
     * @see PieceAvailabilityAlert
     */
    PIECE_AVAILABILITY(piece_availability_alert.alert_type),
    /**
     * posted when torrent_handle::post_trackers() is called
     * <!-- libtorrent:tracker_list_alert -->
     *
     * @see TrackerListAlert
     */
    TRACKER_LIST(tracker_list_alert.alert_type),
    /**
     * libtorrent 2.1, see {@link FilePrioritiesAlert}.
     */
    FILE_PRIORITIES(file_priorities_alert.alert_type),
    /**
     * libtorrent 2.1, see {@link FileStatusAlert}.
     */
    FILE_STATUS(file_status_alert.alert_type),
    /**
     * libtorrent 2.1, see {@link IpBanAlert}.
     */
    IP_BAN(ip_ban_alert.alert_type),
    /**
     * A native value jlibtorrent does not know, for example one added by a newer libtorrent.
     */
    UNKNOWN(-1);

    private static final AlertType[] TABLE = buildTable();

    AlertType(int swigValue) {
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

    /**
     * Finds the alert type for a native alert type id.
     *
     * @param swigValue the native alert type id
     * @return the alert type, or {@code UNKNOWN} if jlibtorrent does not know the id
     */
    public static AlertType fromSwig(int swigValue) {
        if (swigValue < 0 || swigValue >= TABLE.length) {
            return UNKNOWN;
        }
        AlertType t = TABLE[swigValue];
        return t != null ? t : UNKNOWN;
    }

    private static AlertType[] buildTable() {
        AlertType[] arr = new AlertType[Alerts.NUM_ALERT_TYPES];

        arr[0] = UNKNOWN;
        arr[1] = UNKNOWN;
        arr[2] = UNKNOWN;
        arr[3] = UNKNOWN;
        arr[4] = TORRENT_REMOVED;
        arr[5] = READ_PIECE;
        arr[6] = FILE_COMPLETED;
        arr[7] = FILE_RENAMED;
        arr[8] = FILE_RENAME_FAILED;
        arr[9] = PERFORMANCE;
        arr[10] = STATE_CHANGED;
        arr[11] = TRACKER_ERROR;
        arr[12] = TRACKER_WARNING;
        arr[13] = SCRAPE_REPLY;
        arr[14] = SCRAPE_FAILED;
        arr[15] = TRACKER_REPLY;
        arr[16] = DHT_REPLY;
        arr[17] = TRACKER_ANNOUNCE;
        arr[18] = HASH_FAILED;
        arr[19] = PEER_BAN;
        arr[20] = PEER_UNSNUBBED;
        arr[21] = PEER_SNUBBED;
        arr[22] = PEER_ERROR;
        arr[23] = PEER_CONNECT;
        arr[24] = PEER_DISCONNECTED;
        arr[25] = INVALID_REQUEST;
        arr[26] = TORRENT_FINISHED;
        arr[27] = PIECE_FINISHED;
        arr[28] = REQUEST_DROPPED;
        arr[29] = BLOCK_TIMEOUT;
        arr[30] = BLOCK_FINISHED;
        arr[31] = BLOCK_DOWNLOADING;
        arr[32] = UNWANTED_BLOCK;
        arr[33] = STORAGE_MOVED;
        arr[34] = STORAGE_MOVED_FAILED;
        arr[35] = TORRENT_DELETED;
        arr[36] = TORRENT_DELETE_FAILED;
        arr[37] = SAVE_RESUME_DATA;
        arr[38] = SAVE_RESUME_DATA_FAILED;
        arr[39] = TORRENT_PAUSED;
        arr[40] = TORRENT_RESUMED;
        arr[41] = TORRENT_CHECKED;
        arr[42] = URL_SEED;
        arr[43] = FILE_ERROR;
        arr[44] = METADATA_FAILED;
        arr[45] = METADATA_RECEIVED;
        arr[46] = UDP_ERROR;
        arr[47] = EXTERNAL_IP;
        arr[48] = LISTEN_FAILED;
        arr[49] = LISTEN_SUCCEEDED;
        arr[50] = PORTMAP_ERROR;
        arr[51] = PORTMAP;
        arr[52] = PORTMAP_LOG;
        arr[53] = FASTRESUME_REJECTED;
        arr[54] = PEER_BLOCKED;
        arr[55] = DHT_ANNOUNCE;
        arr[56] = DHT_GET_PEERS;
        arr[57] = UNKNOWN;
        arr[58] = CACHE_FLUSHED;
        arr[59] = UNKNOWN;
        arr[60] = LSD_PEER;
        arr[61] = TRACKERID;
        arr[62] = DHT_BOOTSTRAP;
        arr[63] = UNKNOWN;
        arr[64] = TORRENT_ERROR;
        arr[65] = TORRENT_NEED_CERT;
        arr[66] = INCOMING_CONNECTION;
        arr[67] = ADD_TORRENT;
        arr[68] = STATE_UPDATE;
        arr[69] = UNKNOWN;
        arr[70] = SESSION_STATS;
        arr[71] = UNKNOWN;
        arr[72] = UNKNOWN;
        arr[73] = DHT_ERROR;
        arr[74] = DHT_IMMUTABLE_ITEM;
        arr[75] = DHT_MUTABLE_ITEM;
        arr[76] = DHT_PUT;
        arr[77] = I2P;
        arr[78] = DHT_OUTGOING_GET_PEERS;
        arr[79] = LOG;
        arr[80] = TORRENT_LOG;
        arr[81] = PEER_LOG;
        arr[82] = LSD_ERROR;
        arr[83] = DHT_STATS;
        arr[84] = INCOMING_REQUEST;
        arr[85] = DHT_LOG;
        arr[86] = DHT_PKT;
        arr[87] = DHT_GET_PEERS_REPLY;
        arr[88] = DHT_DIRECT_RESPONSE;
        arr[89] = PICKER_LOG;
        arr[90] = SESSION_ERROR;
        arr[91] = DHT_LIVE_NODES;
        arr[92] = SESSION_STATS_HEADER;
        arr[93] = DHT_SAMPLE_INFOHASHES;
        arr[94] = BLOCK_UPLOADED;
        arr[95] = ALERTS_DROPPED;
        arr[96] = SOCKS5_ALERT;
        arr[97] = FILE_PRIO;
        arr[98] = OVERSIZED_FILE;
        arr[99] = TORRENT_CONFLICT;
        arr[100] = PEER_INFO;
        arr[101] = FILE_PROGRESS;
        arr[102] = PIECE_INFO;
        arr[103] = PIECE_AVAILABILITY;
        arr[104] = TRACKER_LIST;
        arr[105] = FILE_PRIORITIES;
        arr[106] = FILE_STATUS;
        arr[107] = IP_BAN;
        return arr;
    }

    /**
     * The native ids of some alert types, for {@link com.frostwire.jlibtorrent.AlertListener#types()}, which asks
     * for the types to receive as an array of ids.
     * <pre>{@code
     * public int[] types() {
     *     return AlertType.codes(AlertType.ADD_TORRENT, AlertType.TORRENT_FINISHED);
     * }
     * }</pre>
     *
     * @param types the alert types, in any number
     * @return the ids, in the same order; an empty array for no types
     */
    public static int[] codes(AlertType... types) {
        int[] ids = new int[types.length];
        for (int i = 0; i < types.length; i++) {
            ids[i] = types[i].swigValue;
        }
        return ids;
    }
}
