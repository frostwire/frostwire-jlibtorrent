package com.frostwire.jlibtorrent.alerts;

import com.frostwire.jlibtorrent.swig.dht_log_alert;

/**
 * debug logging of the DHT when alert_category::dht_log is set in the alert mask.
 * <!-- libtorrent:dht_log_alert -->
 *
 * @author gubatron
 * @author aldenml
 */
public final class DhtLogAlert extends AbstractAlert<dht_log_alert> {

    DhtLogAlert(dht_log_alert alert) {
        super(alert);
    }

    /**
     * The log message.
     *
     * @return the log message
     */
    public String logMessage() {
        return alert.log_message();
    }

    /**
     * The module, or part, of the DHT that produced this log message.
     *
     * @return the dht module
     */
    public DhtModule module() {
        return DhtModule.fromSwig(alert.getModule().swigValue());
    }

    /**
     * The part of the DHT that produced a {@link DhtLogAlert} message.
     */
    public enum DhtModule {

        /**
         * The DHT tracker layer, for example where the DoS blocker logs that it banned a node.
         */
        TRACKER(dht_log_alert.dht_module_t.tracker.swigValue()),
        /**
         * The DHT node itself: handling of incoming requests and node level events.
         */
        NODE(dht_log_alert.dht_module_t.node.swigValue()),
        /**
         * The routing table: nodes being added, replaced or removed.
         */
        ROUTING_TABLE(dht_log_alert.dht_module_t.routing_table.swigValue()),
        /**
         * The RPC manager: outstanding requests to other nodes, their timeouts and responses.
         */
        RPC_MANAGER(dht_log_alert.dht_module_t.rpc_manager.swigValue()),
        /**
         * Traversal algorithms: the lookups (bootstrap, get_peers, announce, get/put item) that walk the DHT.
         */
        TRAVERSAL(dht_log_alert.dht_module_t.traversal.swigValue()),
        /**
         * A native value jlibtorrent does not know, for example one added by a newer libtorrent.
         */
        UNKNOWN(-1);

        DhtModule(int swigValue) {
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
        public static DhtModule fromSwig(int swigValue) {
            DhtModule[] enumValues = DhtModule.class.getEnumConstants();
            for (DhtModule ev : enumValues) {
                if (ev.swig() == swigValue) {
                    return ev;
                }
            }
            return UNKNOWN;
        }
    }
}
