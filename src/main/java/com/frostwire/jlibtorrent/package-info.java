/**
 * The jlibtorrent API: a Java binding of the libtorrent BitTorrent library.
 * <p>
 * Start with {@link com.frostwire.jlibtorrent.SessionManager}, add torrents and read what happens
 * through the alerts in {@link com.frostwire.jlibtorrent.alerts}.
 * <p>
 * <b>Units.</b> Unless a method says otherwise: sizes and transfers are in bytes, rates in bytes
 * per second, indices count from 0, and a progress value is a fraction between 0 and 1. Time
 * values state their unit in the method documentation: some are seconds, several are milliseconds.
 * <p>
 * <b>Attribution.</b> Much of this documentation is adapted from the documentation of libtorrent,
 * BSD-3-Clause, Copyright (c) Arvid Norberg. Identifiers written in {@code snake_case} (for
 * example {@code settings_pack::max_queued_disk_bytes}) are libtorrent's C++ names. The text is
 * extracted from libtorrent's headers by {@code tools/lt_docs.py}; the libtorrent license is in
 * its repository and does not change the license of jlibtorrent.
 */
package com.frostwire.jlibtorrent;
