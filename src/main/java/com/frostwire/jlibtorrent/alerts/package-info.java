/**
 * The alerts libtorrent posts when something happens in a session, a torrent or a peer.
 * <p>
 * Every alert is one of the {@link com.frostwire.jlibtorrent.alerts.AlertType} kinds and has a typed
 * class, for example {@link com.frostwire.jlibtorrent.alerts.TorrentFinishedAlert}. Which alerts a
 * session posts depends on its alert mask, see the {@code *_NOTIFICATION} categories of
 * {@link com.frostwire.jlibtorrent.alerts.Alert}.
 * <p>
 * Documentation adapted from libtorrent, BSD-3-Clause, Copyright (c) Arvid Norberg.
 */
package com.frostwire.jlibtorrent.alerts;
