package com.frostwire.jlibtorrent.alerts;

import com.frostwire.jlibtorrent.ErrorCode;
import com.frostwire.jlibtorrent.swig.save_resume_data_failed_alert;

/**
 * This alert is generated instead of ``save_resume_data_alert`` if there was an error
 * generating the resume data. ``error`` describes what went wrong.
 *
 * @author gubatron
 * @author aldenml
 */
public final class SaveResumeDataFailedAlert extends TorrentAlert<save_resume_data_failed_alert> {

    SaveResumeDataFailedAlert(save_resume_data_failed_alert alert) {
        super(alert);
    }

    /**
     * the error code from the resume_data failure
     * <!-- libtorrent:save_resume_data_failed_alert::error -->
     */
    public ErrorCode error() {
        return new ErrorCode(alert.getError());
    }
}
