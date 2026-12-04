package com.frostwire.jlibtorrent.alerts;

import com.frostwire.jlibtorrent.Sha1Hash;
import com.frostwire.jlibtorrent.swig.dht_get_peers_alert;

/**
 * This alert is generated when a DHT node sends a ``get_peers`` message to
 * our DHT node. It belongs to the ``dht_notification`` category.
 *
 * @author gubatron
 * @author aldenml
 */
public final class DhtGetPeersAlert extends AbstractAlert<dht_get_peers_alert> {

    DhtGetPeersAlert(dht_get_peers_alert alert) {
        super(alert);
    }

    /**
     * The info-hash the DHT node asked peers for in its {@code get_peers} message.
     *
     * @return the info-hash
     */
    public Sha1Hash infoHash() {
        return new Sha1Hash(alert.getInfo_hash());
    }
}
