package com.frostwire.jlibtorrent;

import com.frostwire.jlibtorrent.alerts.SessionStatsAlert;

/**
 * Aggregated session-wide statistics with sliding average tracking.
 * <p>
 * {@code SessionStats} keeps the transfer totals and rates of the whole session. It tracks payload
 * bytes (actual torrent data), protocol overhead (BitTorrent protocol messages) and IP-level
 * overhead separately for uploaded and downloaded traffic. {@link SessionManager} creates one
 * instance, feeds it from the session statistics alerts (about once a second) and exposes it as
 * {@link SessionManager#stats()}; applications only read it.
 * <p>
 * <b>Units:</b> totals are in bytes, rates in bytes per second, {@link #dhtNodes()} is a count.
 * <p>
 * <b>Understanding Network Traffic Layers:</b>
 * <pre>
 * Total = Payload + Protocol overhead + IP overhead
 *
 * Payload:      file data of the torrents (net.sent_payload_bytes / net.recv_payload_bytes)
 * Protocol:     BitTorrent messages around it (net.sent_bytes - net.sent_payload_bytes)
 * IP overhead:  estimated TCP/IP and uTP header bytes (net.sent_ip_overhead_bytes),
 *               libtorrent estimates it with an MTU of 1500
 * </pre>
 * <p>
 * <b>Reading the statistics:</b>
 * <pre>{@code
 * SessionStats stats = sm.stats();
 *
 * long totalDown = stats.totalDownload();   // bytes since the session started
 * long totalUp = stats.totalUpload();       // bytes since the session started
 * long downloadRate = stats.downloadRate(); // bytes per second, 5 second average
 * long uploadRate = stats.uploadRate();     // bytes per second, 5 second average
 * long dhtNodes = stats.dhtNodes();         // nodes in the DHT routing table
 *
 * System.out.printf("Down %d KiB/s, up %d KiB/s, %d DHT nodes%n",
 *         downloadRate / 1024, uploadRate / 1024, dhtNodes);
 * }</pre>
 * <p>
 * <b>Rate calculation (5 second average):</b>
 * <ul>
 *   <li>Rates are smoothed to avoid jitter: {@code avg = avg * 4/5 + sample / 5}, where the sample is
 *       the bytes of the last interval scaled to one second</li>
 *   <li>The newest sample weighs 20%, the history 80%</li>
 *   <li>Totals are exact counters, they are not smoothed</li>
 * </ul>
 *
 * @see StatsMetric - Metric names and indices
 * @see SessionStatsAlert - Provides updated statistics
 * @see SessionManager#postSessionStats() - Request stats update
 *
 * @author gubatron
 * @author aldenml
 */
public final class SessionStats {

    // these are the channels we keep stats for
    private static final int UPLOAD_PAYLOAD = 0;
    private static final int UPLOAD_PROTOCOL = 1;
    private static final int UPLOAD_IP_PROTOCOL = 2;
    private static final int DOWNLOAD_PAYLOAD = 3;
    private static final int DOWNLOAD_PROTOCOL = 4;
    private static final int DOWNLOAD_IP_PROTOCOL = 5;
    private static final int NUM_AVERAGES = 6;

    private final Average[] stat;

    private long lastTickTime;
    private long dhtNodes;

    SessionStats() {
        this.stat = new Average[NUM_AVERAGES];
        for (int i = 0; i < this.stat.length; i++) {
            this.stat[i] = new Average();
        }
    }

    /**
     * Total bytes downloaded by the session since this object was created (or last cleared):
     * payload + protocol + IP overhead, see the class description.
     * <p>
     * Unit: bytes. Cumulative: it only grows, and it is not persisted across process restarts.
     * It is the sum of {@code net.recv_bytes} (payload and BitTorrent protocol bytes) and
     * {@code net.recv_ip_overhead_bytes} (an estimate of the TCP/IP and uTP header cost), taken
     * from the {@link com.frostwire.jlibtorrent.alerts.SessionStatsAlert} counters.
     *
     * @return bytes downloaded so far, 0 until the first stats alert has been processed
     * @see StatsMetric#NET_RECV_BYTES_COUNTER_NAME
     */
    public long totalDownload() {
        return stat[DOWNLOAD_PAYLOAD].total() +
                stat[DOWNLOAD_PROTOCOL].total() +
                stat[DOWNLOAD_IP_PROTOCOL].total();
    }

    /**
     * Total bytes uploaded by the session since this object was created (or last cleared):
     * payload + protocol + IP overhead, see the class description.
     * <p>
     * Unit: bytes. Cumulative: it only grows, and it is not persisted across process restarts.
     * It is the sum of {@code net.sent_bytes} (payload and BitTorrent protocol bytes) and
     * {@code net.sent_ip_overhead_bytes} (an estimate of the TCP/IP and uTP header cost).
     *
     * @return bytes uploaded so far, 0 until the first stats alert has been processed
     * @see StatsMetric#NET_SENT_BYTES_COUNTER_NAME
     */
    public long totalUpload() {
        return stat[UPLOAD_PAYLOAD].total() +
                stat[UPLOAD_PROTOCOL].total() +
                stat[UPLOAD_IP_PROTOCOL].total();
    }

    /**
     * Current download rate of the whole session: payload + protocol + IP overhead, smoothed
     * with a 5 second sliding average (see the class description).
     * <p>
     * Unit: bytes per second. This is the rate on the wire, so it is higher than the sum of the
     * per-torrent payload download rates ({@link TorrentStatus#downloadPayloadRate()}).
     *
     * @return the smoothed download rate in bytes per second, 0 when idle
     */
    public long downloadRate() {
        return stat[DOWNLOAD_PAYLOAD].rate() +
                stat[DOWNLOAD_PROTOCOL].rate() +
                stat[DOWNLOAD_IP_PROTOCOL].rate();
    }

    /**
     * Current upload rate of the whole session: payload + protocol + IP overhead, smoothed
     * with a 5 second sliding average (see the class description).
     * <p>
     * Unit: bytes per second. This is the rate on the wire, so it is higher than the sum of the
     * per-torrent payload upload rates ({@link TorrentStatus#uploadPayloadRate()}).
     *
     * @return the smoothed upload rate in bytes per second, 0 when idle
     */
    public long uploadRate() {
        return stat[UPLOAD_PAYLOAD].rate() +
                stat[UPLOAD_PROTOCOL].rate() +
                stat[UPLOAD_IP_PROTOCOL].rate();
    }

    /**
     * Number of nodes in the DHT routing table at the time of the last stats alert.
     * <p>
     * Unit: node count (a gauge, it goes up and down). It is the {@code dht.dht_nodes} metric,
     * see {@link StatsMetric#DHT_NODES_GAUGE_NAME}. It stays 0 while the DHT is disabled or has
     * not bootstrapped yet.
     *
     * @return the number of DHT routing table nodes
     */
    public long dhtNodes() {
        return dhtNodes;
    }

    void update(SessionStatsAlert alert) {
        long now = System.currentTimeMillis();
        long tickIntervalMs = now - lastTickTime;
        lastTickTime = now;

        long received = alert.value(StatsMetric.NET_RECV_BYTES_COUNTER_INDEX);
        long payload = alert.value(StatsMetric.NET_RECV_PAYLOAD_BYTES_COUNTER_INDEX);
        long protocol = received - payload;
        long ip = alert.value(StatsMetric.NET_RECV_IP_OVERHEAD_BYTES_COUNTER_INDEX);

        payload -= stat[DOWNLOAD_PAYLOAD].total();
        protocol -= stat[DOWNLOAD_PROTOCOL].total();
        ip -= stat[DOWNLOAD_IP_PROTOCOL].total();
        stat[DOWNLOAD_PAYLOAD].add(payload);
        stat[DOWNLOAD_PROTOCOL].add(protocol);
        stat[DOWNLOAD_IP_PROTOCOL].add(ip);

        long sent = alert.value(StatsMetric.NET_SENT_BYTES_COUNTER_INDEX);
        payload = alert.value(StatsMetric.NET_SENT_PAYLOAD_BYTES_COUNTER_INDEX);
        protocol = sent - payload;
        ip = alert.value(StatsMetric.NET_SENT_IP_OVERHEAD_BYTES_COUNTER_INDEX);

        payload -= stat[UPLOAD_PAYLOAD].total();
        protocol -= stat[UPLOAD_PROTOCOL].total();
        ip -= stat[UPLOAD_IP_PROTOCOL].total();
        stat[UPLOAD_PAYLOAD].add(payload);
        stat[UPLOAD_PROTOCOL].add(protocol);
        stat[UPLOAD_IP_PROTOCOL].add(ip);

        tick(tickIntervalMs);
        dhtNodes = alert.value(StatsMetric.DHT_NODES_GAUGE_INDEX);
    }

    void clear() {
        for (int i = 0; i < NUM_AVERAGES; ++i) {
            stat[i].clear();
        }
        dhtNodes = 0;
    }

    // should be called once every second
    private void tick(long tickIntervalMs) {
        for (int i = 0; i < NUM_AVERAGES; ++i) {
            stat[i].tick(tickIntervalMs);
        }
    }

    private static final class Average {

        // total counters
        private long totalCounter;

        // the accumulator for this second.
        private long counter;

        // sliding average
        private long averageSec5;

        public Average() {
        }

        public void add(long count) {
            counter += count;
            totalCounter += count;
        }

        // should be called once every second
        public void tick(long tickIntervalMs) {
            if (tickIntervalMs >= 1) {
                long sample = (counter * 1000) / tickIntervalMs;
                averageSec5 = (averageSec5 * 4) / 5 + sample / 5;
                counter = 0;
            }
        }

        public long rate() {
            return averageSec5;
        }

        public long total() {
            return totalCounter;
        }

        public void clear() {
            counter = 0;
            averageSec5 = 0;
            totalCounter = 0;
        }
    }
}
