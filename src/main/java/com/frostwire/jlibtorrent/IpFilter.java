package com.frostwire.jlibtorrent;

import com.frostwire.jlibtorrent.swig.address;
import com.frostwire.jlibtorrent.swig.ip_filter;

/**
 * A set of blocked IP address ranges, the Java form of libtorrent's {@code ip_filter}.
 * <p>
 * Build one, or take a copy of the session's, add ranges, and give it back to the session with
 * {@link SessionManager#ipFilter(IpFilter)}. The session keeps its own copy, so changing this object
 * afterwards has no effect until it is applied again. Ranges are given as text, IPv4 or IPv6, both ends
 * included. A filter that is no longer needed can be {@link #close() closed} to free its native memory
 * right away, otherwise the garbage collector does it.
 * <pre>{@code
 * try (IpFilter filter = session.ipFilter()) {          // a copy of the current filter
 *     filter.block("10.0.0.0", "10.255.255.255");
 *     filter.block("2001:db8::", "2001:db8:ffff:ffff:ffff:ffff:ffff:ffff");
 *     session.ipFilter(filter);
 * }
 * }</pre>
 * The filter applies to torrents that have {@link TorrentFlags#APPLY_IP_FILTER} (the default) and, with
 * {@code SettingsPack.applyFilterToDht}, to DHT nodes.
 */
public final class IpFilter implements AutoCloseable {

    private static final long BLOCKED = ip_filter.access_flags.blocked.swigValue();

    private final ip_filter f;

    /**
     * Wraps a native ip_filter. No copy is made.
     *
     * @param f the native object
     */
    public IpFilter(ip_filter f) {
        this.f = f;
    }

    /**
     * Creates an empty filter: it blocks nothing.
     */
    public IpFilter() {
        this(new ip_filter());
    }

    /**
     * Gives access to the native object this class wraps.
     * <p>
     * Advanced use only: the {@code swig} package is generated code and not part of the stable API.
     *
     * @return the underlying native object
     */
    public ip_filter swig() {
        return f;
    }

    /**
     * Whether no range was added, or all of them were cleared by replacing the filter.
     *
     * @return true when the filter blocks nothing
     */
    public boolean isEmpty() {
        return f.empty();
    }

    /**
     * Blocks the addresses from {@code first} to {@code last}, both included. Overlapping ranges are
     * merged by libtorrent. Both ends must be of the same IP version.
     *
     * @param first the first blocked address, such as {@code "192.168.0.0"}
     * @param last  the last blocked address, such as {@code "192.168.255.255"}
     * @throws IllegalArgumentException if an end is not an IP address or the versions differ
     */
    public void block(String first, String last) {
        addRule(first, last, true);
    }

    /**
     * Sets the access of the addresses from {@code first} to {@code last}, both included, which lets a
     * range inside a blocked one be allowed again. See {@link #block(String, String)}.
     *
     * @param first   the first address of the range
     * @param last    the last address of the range
     * @param blocked true to block the range, false to allow it
     * @throws IllegalArgumentException if an end is not an IP address or the versions differ
     */
    public void addRule(String first, String last, boolean blocked) {
        Address a = new Address(first);
        Address b = new Address(last);
        if (a.isV4() != b.isV4()) {
            throw new IllegalArgumentException("the range ends are of different IP versions: " + first + " and " + last);
        }
        f.add_rule(a.swig(), b.swig(), blocked ? BLOCKED : 0L);
    }

    /**
     * Whether an address is inside a blocked range.
     *
     * @param ip an IPv4 or IPv6 address
     * @return true when the filter blocks it
     * @throws IllegalArgumentException if {@code ip} is not an IP address
     */
    public boolean isBlocked(String ip) {
        return isBlocked(new Address(ip));
    }

    /**
     * Whether an address is inside a blocked range.
     *
     * @param ip the address
     * @return true when the filter blocks it
     */
    public boolean isBlocked(Address ip) {
        address a = ip.swig();
        return (f.access(a) & BLOCKED) != 0;
    }

    /**
     * Frees the native filter now. The object cannot be used afterwards.
     */
    @Override
    public void close() {
        f.delete();
    }
}
