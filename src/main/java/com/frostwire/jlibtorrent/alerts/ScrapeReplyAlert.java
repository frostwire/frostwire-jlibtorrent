package com.frostwire.jlibtorrent.alerts;

import com.frostwire.jlibtorrent.swig.scrape_reply_alert;

/**
 * This alert is generated when a scrape request succeeds.
 *
 * @author gubatron
 * @author aldenml
 */
public final class ScrapeReplyAlert extends TrackerAlert<scrape_reply_alert> {

    /**
     * Wraps an existing native libtorrent {@code scrape_reply_alert} object. No copy is made.
     *
     * @param alert the native object to wrap
     */
    public ScrapeReplyAlert(scrape_reply_alert alert) {
        super(alert);
    }

    /**
     * The number of incomplete peers (downloaders) the tracker reported in its scrape response.
     *
     * @return the downloader count, -1 if the response was malformed
     */
    public int getIncomplete() {
        return alert.getIncomplete();
    }

    /**
     * The number of complete peers (seeds) the tracker reported in its scrape response.
     *
     * @return the seed count, -1 if the response was malformed
     */
    public int getComplete() {
        return alert.getComplete();
    }
}
