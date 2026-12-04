package com.frostwire.jlibtorrent.alerts;

import com.frostwire.jlibtorrent.swig.peer_log_alert;

/**
 * This alert is posted by events specific to a peer. It's meant to be used
 * for trouble shooting and debugging. It's not enabled by the default alert
 * mask and is enabled by the ``alert::peer_log_notification`` bit.
 *
 * @author gubatron
 * @author aldenml
 */
public final class PeerLogAlert extends PeerAlert<peer_log_alert> {

    PeerLogAlert(peer_log_alert alert) {
        super(alert);
    }

    /**
     * The kind of event, upper case: for messages, the message name, e.g. {@code "HANDSHAKE"}.
     * <p>
     * libtorrent 2.1 made it an enum ({@link #event()}); this is its name, the same string
     * libtorrent 2.0 gave for the events both versions have.
     *
     * @return the event type
     */
    public String eventType() {
        return alert.getEvent_type().toString().toUpperCase(java.util.Locale.ROOT);
    }

    /**
     * enum indicating the kind of event. For messages, this is the message name.
     * <!-- libtorrent:peer_log_alert::event_type -->
     *
     * @return the kind of event (libtorrent 2.1)
     */
    public peer_log_alert.event_t event() {
        return alert.getEvent_type();
    }

    /**
     * Whether the logged event is a message coming in or going out, or plain information.
     *
     * @return the direction
     */
    public Direction direction() {
        return Direction.fromSwig(alert.getDirection().swigValue());
    }

    /**
     * Returns the log message.
     *
     * @return the log message
     */
    public String logMessage() {
        return alert.log_message();
    }

    /**
     * Describes whether this log refers to in-flow or out-flow of the
     * peer. The exception is  which is neither incoming or outgoing.
     */
    public enum Direction {

        /**
         * A BitTorrent message received from the peer.
         */
        INCOMING_MESSAGE(peer_log_alert.direction_t.incoming_message.swigValue()),

        /**
         * A BitTorrent message sent to the peer.
         */
        OUTGOING_MESSAGE(peer_log_alert.direction_t.outgoing_message.swigValue()),

        /**
         * A log line of the connection when it is an incoming one, that is one the peer opened to us.
         */
        INCOMING(peer_log_alert.direction_t.incoming.swigValue()),

        /**
         * A log line of the connection when it is an outgoing one, that is one we opened to the peer.
         */
        OUTGOING(peer_log_alert.direction_t.outgoing.swigValue()),

        /**
         * Informational log line about the peer, not tied to one message.
         */
        INFO(peer_log_alert.direction_t.info.swigValue()),

        /**
         * A native value jlibtorrent does not know, for example one added by a newer libtorrent.
         */
        UNKNOWN(-1);

        Direction(int swigValue) {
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
         * Finds the constant for a native libtorrent value.
         *
         * @param swigValue the native value
         * @return the matching constant, or {@code UNKNOWN} if jlibtorrent does not know the value (for example one added by a newer libtorrent)
         */
        public static Direction fromSwig(int swigValue) {
            Direction[] enumValues = Direction.class.getEnumConstants();
            for (Direction ev : enumValues) {
                if (ev.swig() == swigValue) {
                    return ev;
                }
            }
            return UNKNOWN;
        }
    }
}
