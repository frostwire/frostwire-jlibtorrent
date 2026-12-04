package com.frostwire.jlibtorrent.alerts;

import com.frostwire.jlibtorrent.ErrorCode;
import com.frostwire.jlibtorrent.swig.tracker_error_alert;

/**
 * This alert is generated on tracker time outs, premature disconnects, invalid response or
 * a HTTP response other than "200 OK". From the alert you can get the handle to the torrent
 * the tracker belongs to.
 * <p>
 * The  member says how many times in a row this tracker has failed.
 *  contains the code returned from the HTTP server. 401 means the tracker needs
 * authentication, 404 means not found etc. If the tracker timed out, the code will be set
 * to 0.
 *
 * @author gubatron
 * @author aldenml
 */
public final class TrackerErrorAlert extends TrackerAlert<tracker_error_alert> {

    TrackerErrorAlert(tracker_error_alert alert) {
        super(alert);
    }

    /**
     * This member says how many times in a row this tracker has failed.
     * <!-- libtorrent:tracker_error_alert::times_in_row -->
     *
     * @return the number of consecutive announce failures
     */
    public int timesInRow() {
        return alert.getTimes_in_row();
    }

    /**
     * the error code indicating why the tracker announce failed. If it is is <code>lt::errors::tracker_failure</code> the failure_reason() might contain a more detailed description of why the tracker rejected the request. HTTP status codes indicating errors are also set in this field.
     * <!-- libtorrent:tracker_error_alert::error -->
     */
    public ErrorCode error() {
        return new ErrorCode(alert.getError());
    }

    /**
     * The message associated with this error.
     *
     * @return the error message.
     */
    public String errorMessage() {
        return alert.error_message();
    }
}
