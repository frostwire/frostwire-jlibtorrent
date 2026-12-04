package com.frostwire.jlibtorrent.alerts;

import com.frostwire.jlibtorrent.BDecodeNode;
import com.frostwire.jlibtorrent.Entry;
import com.frostwire.jlibtorrent.UdpEndpoint;
import com.frostwire.jlibtorrent.swig.dht_direct_response_alert;

/**
 * This is posted exactly once for every call to
 * {@link com.frostwire.jlibtorrent.SessionHandle#dhtDirectRequest(UdpEndpoint, Entry, long)}.
 * <p>
 * If the request failed,  will return a default constructed .
 *
 * @author gubatron
 * @author aldenml
 */
public final class DhtDirectResponseAlert extends AbstractAlert<dht_direct_response_alert> {

    DhtDirectResponseAlert(dht_direct_response_alert alert) {
        super(alert);
    }

    /**
     * The user data that was passed with the {@code dht_direct_request} call, so the response can be matched to the request.
     *
     * @return the user data
     */
    public long userdata() {
        return alert.get_userdata().get();
    }

    /**
     * The DHT node the request was sent to.
     *
     * @return the node endpoint
     */
    public UdpEndpoint endpoint() {
        return new UdpEndpoint(alert.get_endpoint());
    }

    /**
     * The bdecoded response message. It is an empty (default constructed) node if the request failed or timed out.
     *
     * @return the response
     */
    public BDecodeNode response() {
        return new BDecodeNode(alert.response());
    }
}
