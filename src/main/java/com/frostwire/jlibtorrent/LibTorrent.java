package com.frostwire.jlibtorrent;

import com.frostwire.jlibtorrent.swig.libtorrent;
import com.frostwire.jlibtorrent.swig.libtorrent_jni;
import com.frostwire.jlibtorrent.swig.stats_metric_vector;

import java.util.ArrayList;
import java.util.List;

/**
 * System information and version utilities for libtorrent and jlibtorrent.
 * <p>
 * {@code LibTorrent} provides access to library version information, dependency versions,
 * platform capabilities, and session metrics. This is useful for logging, debugging,
 * feature detection, and reporting.
 * <p>
 * <b>Version Information:</b>
 * <pre>
 * // Get version info for debugging and logs
 * System.out.println("LibTorrent version: " + LibTorrent.version());
 * System.out.println("LibTorrent version num: " + LibTorrent.versionNum());
 * System.out.println("LibTorrent revision: " + LibTorrent.revision());
 *
 * System.out.println("JLibTorrent version: " + LibTorrent.jlibtorrentVersion());
 *
 * System.out.println("Boost version: " + LibTorrent.boostVersion());
 * System.out.println("OpenSSL version: " + LibTorrent.opensslVersion());
 *
 * // Output example:
 * // LibTorrent version: 2.1.2
 * // LibTorrent version num: 20102
 * // LibTorrent revision: f29e8b53368ea475a36d9d293d063b61f82bfb59
 * // JLibTorrent version: 2.1.3.0
 * // Boost version: 1_78_0
 * // OpenSSL version: OpenSSL 1.1.1n  15 Mar 2022
 * </pre>
 * <p>
 * <b>Platform Detection and Capabilities:</b>
 * <pre>
 * // Check for ARM NEON support (ARM optimization)
 * if (LibTorrent.hasArmNeonSupport()) {
 *     System.out.println("Running on ARM with NEON support");
 * } else {
 *     System.out.println("Not running ARM NEON platform");
 * }
 * </pre>
 * <p>
 * <b>Session Metrics Discovery:</b>
 * <pre>
 * // Get all available metrics for session statistics
 * List&lt;StatsMetric&gt; metrics = LibTorrent.sessionStatsMetrics();
 *
 * System.out.println("Available session metrics: " + metrics.size());
 * for (StatsMetric metric : metrics) {
 *     System.out.println("  " + metric.name() + " (index " + metric.valueIndex() + ")");
 * }
 *
 * // Example output (first few):
 * // Available session metrics: 150+
 * //   net.sent_payload_bytes (index 0)
 * //   net.recv_payload_bytes (index 1)
 * //   net.sent_bytes (index 2)
 * //   net.recv_bytes (index 3)
 * //   net.read_bytes (index 4)
 * //   ...
 * </pre>
 * <p>
 * <b>Metrics Lookup:</b>
 * <pre>
 * // Find metric index by name
 * int downloadIndex = LibTorrent.findMetricIdx("net.recv_payload_bytes");
 * int uploadIndex = LibTorrent.findMetricIdx("net.sent_payload_bytes");
 *
 * if (downloadIndex >= 0 &amp;&amp; uploadIndex >= 0) {
 *     System.out.println("Found download metric at index: " + downloadIndex);
 *     System.out.println("Found upload metric at index: " + uploadIndex);
 *
 *     // Use these indices with SessionStatsAlert.values()
 *     // to get actual metric values from session statistics
 * } else {
 *     System.out.println("Metric not found");
 * }
 * </pre>
 * <p>
 * <b>Using Metrics with Session Statistics:</b>
 * <pre>
 * // Get session metrics
 * List&lt;StatsMetric&gt; metrics = LibTorrent.sessionStatsMetrics();
 *
 * // Post session stats request
 * sm.postSessionStats();
 *
 * // In your alert listener for SessionStatsAlert:
 * // SessionStatsAlert alert = ...;
 * // long[] values = alert.values();
 *
 * // Look up a metric
 * int idx = LibTorrent.findMetricIdx("net.recv_payload_bytes");
 * if (idx &gt;= 0) {
 *     long bytesReceived = values[idx];
 *     System.out.println("Downloaded: " + bytesReceived + " bytes");
 * }
 * </pre>
 * <p>
 * <b>Typical Use Case - Version Reporting:</b>
 * <pre>
 * // Log library versions on startup
 * String versionInfo = String.format(
 *     "JLibTorrent %s (libtorrent %s, Boost %s, OpenSSL %s)",
 *     LibTorrent.jlibtorrentVersion(),
 *     LibTorrent.version(),
 *     LibTorrent.boostVersion(),
 *     LibTorrent.opensslVersion()
 * );
 * System.out.println(versionInfo);
 *
 * // Report capabilities
 * if (LibTorrent.hasArmNeonSupport()) {
 *     System.out.println("Platform: ARM with NEON optimization");
 * }
 * </pre>
 *
 * @see StatsMetric - For metric structure and information
 * @see SessionManager#postSessionStats() - To request session statistics
 *
 * @author gubatron
 * @author aldenml
 */
public final class LibTorrent {

    private LibTorrent() {
    }

    /**
     * The version number as reported by libtorrent
     *
     * @return the version number
     */
    public static int versionNum() {
        return libtorrent.LIBTORRENT_VERSION_NUM;
    }

    /**
     * The version string as reported by libtorrent
     *
     * @return the version string
     */
    public static String version() {
        return libtorrent.version();
    }

    /**
     * The git revision of libtorrent the native library is using.
     * <p>
     * This is not the internal revision libtorrent reports, since
     * that string is updated from time to time. This library can be
     * using an up to date revision, this string is manually
     * hardcoded in each version of jlibtorrent (it must be the HEAD of the
     * libtorrent submodule, and the first "libtorrent upgraded to" line of
     * changelog.txt; a test checks the latter). See
     * {@link libtorrent#LIBTORRENT_REVISION} for the libtorrent string.
     *
     * @return the git revision
     */
    public static String revision() {
        return "f29e8b53368ea475a36d9d293d063b61f82bfb59";
    }

    /**
     * The version of Boost the native library was built with, as {@code BOOST_VERSION}: {@code major * 100000 + minor * 100 + patch}, for example 108700 for 1.87.0.
     *
     * @return the Boost version number
     */
    public static int boostVersionNum() {
        return libtorrent.boost_version();
    }

    /**
     * The version of Boost the native library was built with, as {@code BOOST_LIB_VERSION}, for example {@code "1_87"}.
     *
     * @return the Boost version string
     */
    public static String boostVersion() {
        return libtorrent.boost_lib_version();
    }

    /**
     * The version of OpenSSL the native library was built with, as {@code OPENSSL_VERSION_NUMBER}.
     *
     * @return the OpenSSL version number
     */
    public static int opensslVersionNum() {
        return libtorrent.openssl_version_number();
    }

    /**
     * The version of OpenSSL the native library was built with, as {@code OPENSSL_VERSION_TEXT}.
     *
     * @return the OpenSSL version text
     */
    public static String opensslVersion() {
        return libtorrent.openssl_version_text();
    }

    /**
     * The version of jlibtorrent the native library belongs to, for example {@code "2.1.2.0"}. The Java and the native code must come from the same version.
     *
     * @return the jlibtorrent version
     */
    public static String jlibtorrentVersion() {
        return libtorrent_jni.jlibtorrentVersion();
    }

    /**
     * This free function returns the list of available metrics exposed by
     * libtorrent's statistics API. Each metric has a name and a *value index*.
     * The value index is the index into the array in session_stats_alert where
     * this metric's value can be found when the session stats is sampled (by
     * calling post_session_stats()).
     *
     * @return the list of all metrics
     */
    public static List<StatsMetric> sessionStatsMetrics() {
        stats_metric_vector v = libtorrent.session_stats_metrics();
        int size = (int) v.size();

        ArrayList<StatsMetric> l = new ArrayList<>(size);

        for (int i = 0; i < size; i++) {
            l.add(new StatsMetric(v.get(i)));
        }

        return l;
    }

    /**
     * given a name of a metric, this function returns the counter index of it,
     * or -1 if it could not be found. The counter index is the index into the
     * values array returned by session_stats_alert.
     *
     * @param name the name of the metric
     * @return the index of the metric
     */
    public static int findMetricIdx(String name) {
        return libtorrent.find_metric_idx_s(name);
    }

    /**
     * Whether the native library was built with WebTorrent: wss:// (WebSocket) trackers and
     * WebRTC peers, which talk to browser clients. Since jlibtorrent 2.1.2.0 every platform's
     * library is meant to have it; a torrent's wss:// trackers are simply not used without it.
     *
     * @return true if libtorrent was built with TORRENT_USE_RTC
     */
    public static boolean hasWebTorrentSupport() {
        return libtorrent.webtorrent_supported();
    }

    /**
     * If the native library is an ARM architecture variant, returns true
     * if the running platform has NEON support.
     *
     * @return true if the running platform has NEON support
     */
    public static boolean hasArmNeonSupport() {
        return libtorrent.arm_neon_support();
    }
}
