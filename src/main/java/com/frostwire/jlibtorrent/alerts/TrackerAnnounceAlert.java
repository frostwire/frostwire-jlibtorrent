package com.frostwire.jlibtorrent.alerts;

import com.frostwire.jlibtorrent.swig.tracker_announce_alert;

/**
 * This alert is generated each time a tracker announce is sent (or attempted to be sent).
 * <p>
 * There are no extra data members in this alert. The url can be found in the base class.
 *
 * @author gubatron
 * @author aldenml
 */
public final class TrackerAnnounceAlert extends TrackerAlert<tracker_announce_alert> {

    /**
     * Wraps an existing native libtorrent {@code tracker_announce_alert} object. No copy is made.
     *
     * @param alert the native object to wrap
     */
    public TrackerAnnounceAlert(tracker_announce_alert alert) {
        super(alert);
    }

    /**
     * Specifies what event was sent to the tracker.
     */
    @SuppressWarnings("unused")
    public TrackerAnnounceEvent getEvent() {
        return TrackerAnnounceEvent.fromSwig(alert.getEvent().swigValue());
    }

    /**
     * The event sent with a tracker announce, as in the tracker protocol.
     */
    public enum TrackerAnnounceEvent {

        /**
         * A regular, periodic announce: no event.
         */
        NONE(0),

        /**
         * The torrent finished downloading.
         */
        COMPLETED(1),

        /**
         * The first announce of the torrent.
         */
        STARTED(2),

        /**
         * The torrent is being stopped; the last announce.
         */
        STOPPED(3),

        /**
         * A native value jlibtorrent does not know, for example one added by a newer libtorrent.
         */
        UNKNOWN(-1);

        TrackerAnnounceEvent(int swigValue) {
            this.swigValue = swigValue;
        }

        private final int swigValue;

        /**
         * The native libtorrent numeric value of this event.
         *
         * @return the native value
         */
        public int getSwig() {
            return swigValue;
        }

        /**
         * Finds the constant for a native libtorrent value.
         *
         * @param swigValue the native value
         * @return the matching constant, or {@code UNKNOWN} if jlibtorrent does not know the value (for example one added by a newer libtorrent)
         */
        public static TrackerAnnounceEvent fromSwig(int swigValue) {
            TrackerAnnounceEvent[] enumValues = TrackerAnnounceEvent.class.getEnumConstants();
            for (TrackerAnnounceEvent ev : enumValues) {
                if (ev.getSwig() == swigValue) {
                    return ev;
                }
            }
            return UNKNOWN;
        }
    }
}
