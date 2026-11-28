package com.frostwire.jlibtorrent;

import com.frostwire.jlibtorrent.swig.address;
import com.frostwire.jlibtorrent.swig.error_code;
import com.frostwire.jlibtorrent.swig.ip_filter;

import java.math.BigInteger;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * A set of IP address ranges (IPv4 and IPv6) that the session refuses to connect to
 * and refuses incoming connections from. It is the high level wrapper of libtorrent's
 * {@code ip_filter}.
 * <p>
 * <b>Basic usage:</b>
 * <pre>{@code
 * try (IpFilter filter = new IpFilter()) {
 *     filter.add("10.0.0.0", "10.255.255.255");            // blocked
 *     filter.add("2001:db8::", "2001:db8:ffff:ffff:ffff:ffff:ffff:ffff");
 *     filter.add(new Address("1.2.3.4"), new Address("1.2.3.9"), IpFilter.BLOCKED);
 *
 *     filter.blocked("10.1.2.3");                          // true
 *     filter.blocked("8.8.8.8");                           // false
 *
 *     SessionManager s = ...;
 *     s.ipFilter(filter);                                  // the session keeps its own copy
 * }
 * }</pre>
 * <p>
 * <b>Overlapping ranges:</b> as in libtorrent, the last range added wins. Adding a range with
 * flags {@link #ALLOWED} punches a hole in previously blocked ranges.
 * <p>
 * <b>Exporting the ranges:</b> the native filter cannot list its ranges (libtorrent's
 * {@code export_filter()} is not exposed by the native glue), so this class keeps a
 * Java side copy of every range added through it, merged into the minimum number of sorted,
 * non overlapping ranges. {@link #export()} is therefore exact for filters built through this
 * class (and for the snapshot returned by {@link SessionManager#ipFilter()} when the session
 * filter was set through {@link SessionManager#ipFilter(IpFilter)} and
 * {@link SessionManager#swig()} was not used since). A filter wrapped around a
 * non empty raw native {@code ip_filter} (see {@link #IpFilter(ip_filter)}) does not know its
 * ranges: {@link #canExport()} returns false and {@link #export()} throws
 * {@link IllegalStateException}.
 * <p>
 * <b>Native lifetime:</b> every instance owns one native {@code ip_filter}, freed by
 * {@link #close()} (idempotent), or by the garbage collector if you forget. The one
 * exception is a filter created with {@link #IpFilter(ip_filter)}: the caller keeps ownership of
 * the raw object it passed in and {@link #close()} does not free it.
 * {@link SessionManager#ipFilter(IpFilter)} copies the filter, so the argument can be closed
 * right after the call, and {@link SessionManager#ipFilter()} returns an independent copy that
 * the caller must close. After {@code close()} every method throws {@link IllegalStateException}.
 * <p>
 * Instances are not thread safe.
 *
 * @author gubatron
 * @author aldenml
 */
public final class IpFilter implements AutoCloseable {

    /**
     * Flags value of a range that is allowed (the default for every address).
     */
    public static final int ALLOWED = 0;

    /**
     * Flags value of a range whose addresses are not connected to nor accepted. It is
     * {@code ip_filter::blocked}.
     */
    public static final int BLOCKED = ip_filter.access_flags.blocked.swigValue();

    /**
     * A range of consecutive addresses, both ends included, with its flags.
     */
    public static final class Range {

        private final Address first;
        private final Address last;
        private final int flags;

        public Range(Address first, Address last, int flags) {
            this.first = first;
            this.last = last;
            this.flags = flags;
        }

        /**
         * @return the first address of the range
         */
        public Address first() {
            return first;
        }

        /**
         * @return the last address of the range (included)
         */
        public Address last() {
            return last;
        }

        /**
         * @return {@link #BLOCKED} or {@link #ALLOWED}
         */
        public int flags() {
            return flags;
        }

        /**
         * @return true when the flags have the {@link #BLOCKED} bit
         */
        public boolean isBlocked() {
            return (flags & BLOCKED) != 0;
        }

        @Override
        public boolean equals(Object o) {
            if (!(o instanceof Range)) {
                return false;
            }
            Range r = (Range) o;
            return flags == r.flags && first.toString().equals(r.first.toString())
                    && last.toString().equals(r.last.toString());
        }

        @Override
        public int hashCode() {
            return (first.toString() + "-" + last.toString()).hashCode() * 31 + flags;
        }

        @Override
        public String toString() {
            return first + "-" + last + (isBlocked() ? " blocked" : " flags=" + flags);
        }
    }

    // non overlapping, non adjacent-equal ranges keyed by their first address, one map per family
    private final TreeMap<BigInteger, long[]> v4 = new TreeMap<>();
    private final TreeMap<BigInteger, long[]> v6 = new TreeMap<>();
    private final TreeMap<BigInteger, BigInteger> v4Last = new TreeMap<>();
    private final TreeMap<BigInteger, BigInteger> v6Last = new TreeMap<>();

    private final ip_filter filter;
    private final boolean owned;
    private boolean closed;
    private boolean exportable;

    /**
     * Creates an empty filter: every address is allowed.
     */
    public IpFilter() {
        this.filter = new ip_filter();
        this.owned = true;
        this.exportable = true;
    }

    /**
     * Wraps a native filter. The caller keeps ownership of {@code filter} ({@link #close()}
     * won't free it). If the native filter is not empty its ranges are unknown, see
     * {@link #canExport()}.
     *
     * @param filter the native object
     */
    public IpFilter(ip_filter filter) {
        this(filter, false);
    }

    // owned: close() frees the native object
    IpFilter(ip_filter filter, boolean owned) {
        if (filter == null) {
            throw new IllegalArgumentException("filter can't be null");
        }
        this.filter = filter;
        this.owned = owned;
        this.exportable = filter.empty();
    }

    /**
     * Copy constructor, the copy owns an independent native filter.
     *
     * @param other the filter to copy
     */
    public IpFilter(IpFilter other) {
        other.checkOpen();
        this.filter = new ip_filter(other.filter);
        this.owned = true;
        this.exportable = other.exportable;
        copy(other.v4, other.v4Last, v4, v4Last);
        copy(other.v6, other.v6Last, v6, v6Last);
    }

    private static void copy(TreeMap<BigInteger, long[]> f, TreeMap<BigInteger, BigInteger> l,
                             TreeMap<BigInteger, long[]> tf, TreeMap<BigInteger, BigInteger> tl) {
        tf.putAll(f);
        tl.putAll(l);
    }

    /**
     * @return the native object, still owned by this instance
     */
    public ip_filter swig() {
        checkOpen();
        return filter;
    }

    /**
     * Marks the range [first, last] with the given flags. Overlapping ranges are overwritten:
     * the last one added wins. Both addresses must be of the same family.
     *
     * @param first the first address of the range
     * @param last  the last address of the range (included), not lower than {@code first}
     * @param flags {@link #BLOCKED} or {@link #ALLOWED}
     * @return this
     * @throws IllegalArgumentException if the addresses are of different families or reversed
     */
    public IpFilter add(Address first, Address last, int flags) {
        checkOpen();
        if (first == null || last == null) {
            throw new IllegalArgumentException("addresses can't be null");
        }
        if (first.isV4() != last.isV4()) {
            throw new IllegalArgumentException("addresses must be of the same family");
        }
        BigInteger lo = toNumber(first);
        BigInteger hi = toNumber(last);
        if (lo.compareTo(hi) > 0) {
            throw new IllegalArgumentException("first address is higher than the last one");
        }
        filter.add_rule(first.swig(), last.swig(), flags & 0xFFFFFFFFL);
        if (first.isV4()) {
            track(v4, v4Last, lo, hi, flags);
        } else {
            track(v6, v6Last, lo, hi, flags);
        }
        return this;
    }

    /**
     * Blocks the range [first, last].
     *
     * @param first the first address, v4 or v6 text
     * @param last  the last address, same family
     * @return this
     * @throws IllegalArgumentException if an address can't be parsed
     */
    public IpFilter add(String first, String last) {
        return add(first, last, BLOCKED);
    }

    /**
     * @see #add(Address, Address, int)
     */
    public IpFilter add(String first, String last, int flags) {
        return add(new Address(first), new Address(last), flags);
    }

    /**
     * Blocks a single address.
     *
     * @param ip the address, v4 or v6 text
     * @return this
     */
    public IpFilter add(String ip) {
        return add(ip, ip, BLOCKED);
    }

    /**
     * Gets the flags of an address.
     *
     * @param address the address to look up
     * @return {@link #BLOCKED} or {@link #ALLOWED}
     */
    public int access(Address address) {
        checkOpen();
        return (int) filter.access(address.swig());
    }

    /**
     * @param address the address to look up
     * @return true if the address is blocked
     */
    public boolean blocked(Address address) {
        return (access(address) & BLOCKED) != 0;
    }

    /**
     * @param ip the address text, v4 or v6
     * @return true if the address is blocked
     * @throws IllegalArgumentException if the text is not an address
     */
    public boolean blocked(String ip) {
        return blocked(new Address(ip));
    }

    /**
     * @return true if the filter has no rules
     */
    public boolean isEmpty() {
        checkOpen();
        return filter.empty();
    }

    /**
     * Removes every rule: every address is allowed again.
     *
     * @return this
     */
    public IpFilter clear() {
        checkOpen();
        // the native object has no clear(): add the whole space as allowed
        filter.add_rule(new Address("0.0.0.0").swig(), new Address("255.255.255.255").swig(), 0);
        filter.add_rule(new Address("::").swig(),
                new Address("ffff:ffff:ffff:ffff:ffff:ffff:ffff:ffff").swig(), 0);
        v4.clear();
        v4Last.clear();
        v6.clear();
        v6Last.clear();
        exportable = true;
        return this;
    }

    /**
     * @return true if {@link #export()} knows every range of this filter
     */
    public boolean canExport() {
        checkOpen();
        return exportable;
    }

    /**
     * The ranges with flags other than {@link #ALLOWED}, in the minimum number of ranges
     * possible: IPv4 ranges first and then IPv6 ranges, each sorted from low to high addresses.
     *
     * @return a new list
     * @throws IllegalStateException if the ranges are unknown, see {@link #canExport()}
     */
    public List<Range> export() {
        checkOpen();
        if (!exportable) {
            throw new IllegalStateException("the ranges of a wrapped native filter are unknown");
        }
        List<Range> r = new ArrayList<>();
        collect(r, v4, v4Last, true);
        collect(r, v6, v6Last, false);
        return r;
    }

    private static void collect(List<Range> out, TreeMap<BigInteger, long[]> f,
                                TreeMap<BigInteger, BigInteger> l, boolean isV4) {
        for (Map.Entry<BigInteger, long[]> e : f.entrySet()) {
            out.add(new Range(fromNumber(e.getKey(), isV4), fromNumber(l.get(e.getKey()), isV4),
                    (int) e.getValue()[0]));
        }
    }

    /**
     * Frees the native filter. Does nothing if already closed, or, for a filter created with
     * {@link #IpFilter(ip_filter)}, if the native object belongs to the caller.
     */
    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        if (owned) {
            filter.delete();
        }
    }

    // called by SessionManager to adopt the ranges it remembers for a native snapshot
    void adopt(List<Range> ranges) {
        v4.clear();
        v4Last.clear();
        v6.clear();
        v6Last.clear();
        for (Range r : ranges) {
            BigInteger lo = toNumber(r.first());
            BigInteger hi = toNumber(r.last());
            if (r.first().isV4()) {
                track(v4, v4Last, lo, hi, r.flags());
            } else {
                track(v6, v6Last, lo, hi, r.flags());
            }
        }
        exportable = true;
    }

    private void checkOpen() {
        if (closed) {
            throw new IllegalStateException("the filter is closed");
        }
    }

    private static void track(TreeMap<BigInteger, long[]> f, TreeMap<BigInteger, BigInteger> l,
                              BigInteger lo, BigInteger hi, int flags) {
        // cut the ranges overlapping [lo, hi]
        Map.Entry<BigInteger, long[]> before = f.lowerEntry(lo);
        if (before != null && l.get(before.getKey()).compareTo(lo) >= 0) {
            BigInteger oldLast = l.get(before.getKey());
            l.put(before.getKey(), lo.subtract(BigInteger.ONE));
            if (oldLast.compareTo(hi) > 0) {
                f.put(hi.add(BigInteger.ONE), before.getValue());
                l.put(hi.add(BigInteger.ONE), oldLast);
            }
        }
        Map.Entry<BigInteger, long[]> inside;
        while ((inside = f.ceilingEntry(lo)) != null && inside.getKey().compareTo(hi) <= 0) {
            BigInteger oldLast = l.remove(inside.getKey());
            f.remove(inside.getKey());
            if (oldLast.compareTo(hi) > 0) {
                f.put(hi.add(BigInteger.ONE), inside.getValue());
                l.put(hi.add(BigInteger.ONE), oldLast);
            }
        }
        if (flags != ALLOWED) {
            f.put(lo, new long[]{flags});
            l.put(lo, hi);
            merge(f, l, lo);
        }
    }

    // joins the range starting at lo with equal flags neighbours that touch it
    private static void merge(TreeMap<BigInteger, long[]> f, TreeMap<BigInteger, BigInteger> l,
                              BigInteger lo) {
        BigInteger start = lo;
        Map.Entry<BigInteger, long[]> prev = f.lowerEntry(start);
        if (prev != null && prev.getValue()[0] == f.get(start)[0]
                && l.get(prev.getKey()).add(BigInteger.ONE).equals(start)) {
            l.put(prev.getKey(), l.remove(start));
            f.remove(start);
            start = prev.getKey();
        }
        BigInteger next = l.get(start).add(BigInteger.ONE);
        long[] nf = f.get(next);
        if (nf != null && nf[0] == f.get(start)[0]) {
            l.put(start, l.remove(next));
            f.remove(next);
        }
    }

    private static BigInteger toNumber(Address a) {
        try {
            byte[] b = InetAddress.getByName(a.toString()).getAddress();
            if (a.isV6() && b.length == 4) {
                // an IPv4 mapped IPv6 address, ::ffff:a.b.c.d
                byte[] m = new byte[16];
                m[10] = (byte) 0xff;
                m[11] = (byte) 0xff;
                System.arraycopy(b, 0, m, 12, 4);
                b = m;
            }
            return new BigInteger(1, b);
        } catch (UnknownHostException e) {
            throw new IllegalArgumentException(e.getMessage());
        }
    }

    private static Address fromNumber(BigInteger n, boolean isV4) {
        int len = isV4 ? 4 : 16;
        byte[] raw = n.toByteArray();
        byte[] b = new byte[len];
        int copy = Math.min(raw.length, len);
        System.arraycopy(raw, raw.length - copy, b, len - copy, copy);
        StringBuilder sb = new StringBuilder();
        if (isV4) {
            for (int i = 0; i < 4; i++) {
                sb.append(i > 0 ? "." : "").append(b[i] & 0xff);
            }
        } else {
            for (int i = 0; i < 16; i += 2) {
                sb.append(i > 0 ? ":" : "").append(Integer.toHexString(((b[i] & 0xff) << 8) | (b[i + 1] & 0xff)));
            }
        }
        error_code ec = new error_code();
        try {
            address a = address.from_string(sb.toString(), ec);
            return new Address(a);
        } finally {
            ec.delete();
        }
    }
}
