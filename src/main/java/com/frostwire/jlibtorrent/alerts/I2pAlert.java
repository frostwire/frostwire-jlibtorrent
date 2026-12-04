package com.frostwire.jlibtorrent.alerts;

import com.frostwire.jlibtorrent.ErrorCode;
import com.frostwire.jlibtorrent.swig.i2p_alert;

/**
 * this alert is used to report errors in the i2p SAM connection.
 *
 * @author gubatron
 * @author aldenml
 */
public final class I2pAlert extends AbstractAlert<i2p_alert> {

    /**
     * Wraps an existing native libtorrent {@code i2p_alert} object. No copy is made.
     *
     * @param alert the native object to wrap
     */
    public I2pAlert(i2p_alert alert) {
        super(alert);
    }

    /**
     * the error that occurred in the i2p SAM connection.
     *
     * @return the error that occurred in the i2p SAM connection
     */
    public ErrorCode getError() {
        return new ErrorCode(alert.getError());
    }
}
