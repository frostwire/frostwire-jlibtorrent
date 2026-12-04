package com.frostwire.jlibtorrent.alerts;

import com.frostwire.jlibtorrent.Sha1Hash;
import com.frostwire.jlibtorrent.Vectors;
import com.frostwire.jlibtorrent.swig.byte_array_32;
import com.frostwire.jlibtorrent.swig.byte_array_64;
import com.frostwire.jlibtorrent.swig.dht_put_alert;

/**
 * This is posted when a DHT put operation completes. This is useful if the
 * client is waiting for a put to complete before shutting down for instance.
 *
 * @author gubatron
 * @author aldenml
 */
public final class DhtPutAlert extends AbstractAlert<dht_put_alert> {

    DhtPutAlert(dht_put_alert alert) {
        super(alert);
    }

    /**
     * The target hash the item was stored under if this was an *immutable*
     * item.
     *
     * @return the target hash the item was stored under if this was an *immutable* item
     */
    public Sha1Hash target() {
        return new Sha1Hash(alert.getTarget());
    }

    /**
     * The public key of the mutable item that was stored. Not meaningful for an immutable item, see {@link #target()}.
     *
     * @return the {@code 32} byte public key
     */
    public byte[] publicKey() {
        byte_array_32 publicKey = alert.get_public_key();
        return Vectors.byte_array2bytes(publicKey);
    }

    /**
     * The signature of the mutable item that was stored.
     *
     * @return the {@code 64} byte signature
     */
    public byte[] signature() {
        byte_array_64 signature = alert.get_signature();
        return Vectors.byte_array2bytes(signature);
    }

    /**
     * The salt the mutable item was stored under; empty if it has none.
     *
     * @return the salt bytes
     */
    public byte[] salt() {
        return Vectors.byte_vector2bytesAndDelete(alert.get_salt());
    }

    /**
     * The sequence number of the mutable item that was stored; it must increase with every update of the item.
     *
     * @return the sequence number
     */
    public long seq() {
        return alert.get_seq();
    }
}
