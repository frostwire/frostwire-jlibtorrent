package com.frostwire.jlibtorrent;

import com.frostwire.jlibtorrent.swig.counters;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * Tests for {@link StatsMetric} including metric discovery and file pool metrics.
 *
 * @author gubatron
 * @author aldenml
 */
public class StatsMetricTest {

    @Test
    public void testListStatsMetric() {
        List<StatsMetric> metrics = LibTorrent.sessionStatsMetrics();

        for (StatsMetric m : metrics) {
            assertEquals(m.valueIndex, LibTorrent.findMetricIdx(m.name));
        }

        assertEquals(-1, LibTorrent.findMetricIdx("anything"));
    }

    /**
     * libtorrent a23acb7b5 added the gauge peer.num_rtc_peers (WebRTC peers) between num_i2p_peers and
     * num_ssl_peers, so every later gauge moved up one slot. The per socket-type peer gauges must follow the order
     * of socket_type_t, which is what libtorrent indexes them with; before the fix the SSL ones were one slot off
     * and SSL uTP peers were counted as half-open. Metric indices must always be looked up by name.
     */
    @Test
    public void testPeerSocketTypeGaugesIncludeRtc() {
        int i2p = LibTorrent.findMetricIdx("peer.num_i2p_peers");
        int rtc = LibTorrent.findMetricIdx("peer.num_rtc_peers");
        int ssl = LibTorrent.findMetricIdx("peer.num_ssl_peers");
        int sslUtp = LibTorrent.findMetricIdx("peer.num_ssl_utp_peers");
        int halfOpen = LibTorrent.findMetricIdx("peer.num_peers_half_open");
        assertTrue(i2p >= 0);
        assertEquals(i2p + 1, rtc);
        assertEquals(rtc + 1, ssl);
        assertEquals(ssl + 3, sslUtp);
        assertEquals(sslUtp + 1, halfOpen);

        // the Java glue must agree with the native list: a stale counters.java would keep the old slots
        int glueI2p = counters.stats_gauge_t.num_i2p_peers.swigValue();
        assertEquals(glueI2p + 1, counters.stats_gauge_t.num_rtc_peers.swigValue());
        assertEquals(glueI2p + 2, counters.stats_gauge_t.num_ssl_peers.swigValue());

        StatsMetric found = null;
        for (StatsMetric m : LibTorrent.sessionStatsMetrics()) {
            if (m.name.equals("peer.num_rtc_peers")) {
                found = m;
            }
        }
        assertNotNull("peer.num_rtc_peers is listed", found);
        assertEquals(StatsMetric.TYPE_GAUGE, found.type);
        assertEquals(rtc, found.valueIndex);
    }

    /**
     * Verify that all file pool counter metric names resolve to valid indices.
     * A valid index is >= 0; -1 means the metric name was not found.
     */
    @Test
    public void testFilePoolCounterMetricIndices() {
        assertNotEquals("FILE_POOL_HITS_COUNTER_INDEX should be a valid index (>= 0)",
                -1, StatsMetric.FILE_POOL_HITS_COUNTER_INDEX);
        assertNotEquals("FILE_POOL_MISSES_COUNTER_INDEX should be a valid index (>= 0)",
                -1, StatsMetric.FILE_POOL_MISSES_COUNTER_INDEX);
        assertNotEquals("FILE_POOL_THREAD_STALL_COUNTER_INDEX should be a valid index (>= 0)",
                -1, StatsMetric.FILE_POOL_THREAD_STALL_COUNTER_INDEX);
        assertNotEquals("FILE_POOL_RACE_COUNTER_INDEX should be a valid index (>= 0)",
                -1, StatsMetric.FILE_POOL_RACE_COUNTER_INDEX);
    }

    /**
     * Verify that the file pool size gauge metric name resolves to a valid index.
     */
    @Test
    public void testFilePoolSizeGaugeMetricIndex() {
        assertNotEquals("FILE_POOL_SIZE_GAUGE_INDEX should be a valid index (>= 0)",
                -1, StatsMetric.FILE_POOL_SIZE_GAUGE_INDEX);
    }

    /**
     * Verify that each file pool metric index is unique (no two metrics share
     * the same index).
     */
    @Test
    public void testFilePoolMetricIndicesAreUnique() {
        int[] indices = {
                StatsMetric.FILE_POOL_HITS_COUNTER_INDEX,
                StatsMetric.FILE_POOL_MISSES_COUNTER_INDEX,
                StatsMetric.FILE_POOL_THREAD_STALL_COUNTER_INDEX,
                StatsMetric.FILE_POOL_RACE_COUNTER_INDEX,
                StatsMetric.FILE_POOL_SIZE_GAUGE_INDEX
        };

        for (int i = 0; i < indices.length; i++) {
            for (int j = i + 1; j < indices.length; j++) {
                assertNotEquals(
                        "File pool metric indices should be unique (index " + i + " vs " + j + ")",
                        indices[i], indices[j]);
            }
        }
    }

    /**
     * Verify that file pool metric names follow the "disk." prefix convention.
     */
    @Test
    public void testFilePoolMetricNamePrefixes() {
        assertTrue("FILE_POOL_HITS should have 'disk.' prefix",
                StatsMetric.FILE_POOL_HITS_COUNTER_NAME.startsWith("disk."));
        assertTrue("FILE_POOL_MISSES should have 'disk.' prefix",
                StatsMetric.FILE_POOL_MISSES_COUNTER_NAME.startsWith("disk."));
        assertTrue("FILE_POOL_THREAD_STALL should have 'disk.' prefix",
                StatsMetric.FILE_POOL_THREAD_STALL_COUNTER_NAME.startsWith("disk."));
        assertTrue("FILE_POOL_RACE should have 'disk.' prefix",
                StatsMetric.FILE_POOL_RACE_COUNTER_NAME.startsWith("disk."));
        assertTrue("FILE_POOL_SIZE should have 'disk.' prefix",
                StatsMetric.FILE_POOL_SIZE_GAUGE_NAME.startsWith("disk."));
    }
}
