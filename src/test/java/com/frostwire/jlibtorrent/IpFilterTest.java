package com.frostwire.jlibtorrent;

import com.frostwire.jlibtorrent.swig.ip_filter;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * {@link IpFilter} on its own and through a real {@link SessionManager}.
 *
 * @author gubatron
 * @author aldenml
 */
public class IpFilterTest {

    private static String r(IpFilter.Range r) {
        return r.first() + "-" + r.last();
    }

    @Test
    public void constants() {
        assertEquals(0, IpFilter.ALLOWED);
        assertEquals(1, IpFilter.BLOCKED);
    }

    @Test
    public void addAndLookupV4() {
        try (IpFilter f = new IpFilter()) {
            assertTrue(f.isEmpty());
            assertSame(f, f.add("10.0.0.0", "10.255.255.255"));
            assertFalse(f.isEmpty());
            assertTrue(f.blocked("10.0.0.0"));
            assertTrue(f.blocked("10.1.2.3"));
            assertTrue(f.blocked(new Address("10.255.255.255")));
            assertFalse(f.blocked("9.255.255.255"));
            assertFalse(f.blocked("11.0.0.0"));
            assertEquals(IpFilter.BLOCKED, f.access(new Address("10.1.1.1")));
            assertEquals(IpFilter.ALLOWED, f.access(new Address("8.8.8.8")));
            assertNotNull(f.swig());
        }
    }

    @Test
    public void addWithAddressesAndSingleIp() {
        try (IpFilter f = new IpFilter()) {
            f.add(new Address("1.2.3.4"), new Address("1.2.3.9"), IpFilter.BLOCKED);
            f.add("5.5.5.5");
            assertTrue(f.blocked("1.2.3.4"));
            assertTrue(f.blocked("1.2.3.9"));
            assertFalse(f.blocked("1.2.3.10"));
            assertTrue(f.blocked("5.5.5.5"));
            assertFalse(f.blocked("5.5.5.6"));
        }
    }

    @Test
    public void v6() {
        try (IpFilter f = new IpFilter()) {
            f.add("2001:db8::", "2001:db8:ffff:ffff:ffff:ffff:ffff:ffff");
            f.add("::1");
            assertTrue(f.blocked("2001:db8::1"));
            assertTrue(f.blocked("2001:db8:1234::"));
            assertFalse(f.blocked("2001:db9::"));
            assertTrue(f.blocked("::1"));
            assertFalse(f.blocked("::2"));
            assertFalse(f.blocked("10.0.0.1"));
            List<IpFilter.Range> ex = f.export();
            assertEquals(2, ex.size());
            assertEquals("::1-::1", r(ex.get(0)));
            assertEquals("2001:db8::-2001:db8:ffff:ffff:ffff:ffff:ffff:ffff", r(ex.get(1)));
        }
    }

    @Test
    public void v4MappedV6() {
        try (IpFilter f = new IpFilter()) {
            f.add("::ffff:1.2.3.4");
            assertTrue(f.blocked("::ffff:1.2.3.4"));
            assertEquals(1, f.export().size());
            assertTrue(f.export().get(0).first().isV6());
        }
    }

    @Test
    public void exportMergesAndSorts() {
        try (IpFilter f = new IpFilter()) {
            f.add("20.0.0.0", "20.0.0.9");
            f.add("10.0.0.0", "10.0.0.9");
            f.add("10.0.0.10", "10.0.0.19"); // adjacent: merges
            f.add("10.0.0.5", "10.0.0.7");   // inside: nothing changes
            f.add("30.0.0.1", "30.0.0.1");
            f.add("::5", "::9");
            List<IpFilter.Range> ex = f.export();
            assertEquals(4, ex.size());
            assertEquals("10.0.0.0-10.0.0.19", r(ex.get(0)));
            assertEquals("20.0.0.0-20.0.0.9", r(ex.get(1)));
            assertEquals("30.0.0.1-30.0.0.1", r(ex.get(2)));
            assertTrue(ex.get(3).first().isV6());
            for (IpFilter.Range x : ex) {
                assertTrue(x.isBlocked());
                assertEquals(IpFilter.BLOCKED, x.flags());
            }
            // the native filter agrees with every exported range
            assertTrue(f.blocked("10.0.0.15"));
        }
    }

    @Test
    public void overlappingRangesLastWins() {
        try (IpFilter f = new IpFilter()) {
            f.add("10.0.0.0", "10.0.0.99");
            f.add("10.0.0.50", "10.0.0.59", IpFilter.ALLOWED); // a hole
            assertTrue(f.blocked("10.0.0.49"));
            assertFalse(f.blocked("10.0.0.50"));
            assertFalse(f.blocked("10.0.0.59"));
            assertTrue(f.blocked("10.0.0.60"));
            List<IpFilter.Range> ex = f.export();
            assertEquals(2, ex.size());
            assertEquals("10.0.0.0-10.0.0.49", r(ex.get(0)));
            assertEquals("10.0.0.60-10.0.0.99", r(ex.get(1)));

            // a wider range swallows everything
            f.add("10.0.0.0", "10.0.1.0");
            ex = f.export();
            assertEquals(1, ex.size());
            assertEquals("10.0.0.0-10.0.1.0", r(ex.get(0)));

            // overlap on the left and the right edges
            f.add("9.255.255.250", "10.0.0.5");
            f.add("10.0.0.255", "10.0.1.10");
            ex = f.export();
            assertEquals(1, ex.size());
            assertEquals("9.255.255.250-10.0.1.10", r(ex.get(0)));

            // allowed over the head of a range
            f.add("9.255.255.250", "10.0.0.0", IpFilter.ALLOWED);
            ex = f.export();
            assertEquals("10.0.0.1-10.0.1.10", r(ex.get(0)));
            assertFalse(f.blocked("10.0.0.0"));
            assertTrue(f.blocked("10.0.0.1"));
        }
    }

    @Test
    public void rangeEqualsHashCodeToString() {
        try (IpFilter f = new IpFilter(); IpFilter g = new IpFilter()) {
            f.add("1.1.1.1", "1.1.1.9");
            g.add("1.1.1.1", "1.1.1.9");
            IpFilter.Range a = f.export().get(0);
            IpFilter.Range b = g.export().get(0);
            assertEquals(a, b);
            assertEquals(a.hashCode(), b.hashCode());
            assertEquals("1.1.1.1-1.1.1.9 blocked", a.toString());
            assertFalse(a.equals(null));
            assertFalse(a.equals("x"));
            IpFilter.Range other = new IpFilter.Range(a.first(), a.last(), 2);
            assertFalse(a.equals(other));
            assertFalse(other.isBlocked());
            assertEquals("1.1.1.1-1.1.1.9 flags=2", other.toString());
            assertFalse(a.equals(new IpFilter.Range(a.first(), new Address("1.1.1.10"), 1)));
            assertFalse(a.equals(new IpFilter.Range(new Address("1.1.1.0"), a.last(), 1)));
        }
    }

    @Test
    public void clear() {
        try (IpFilter f = new IpFilter()) {
            f.add("10.0.0.0", "10.255.255.255");
            f.add("2001:db8::", "2001:db8::ffff");
            assertSame(f, f.clear());
            assertTrue(f.isEmpty());
            assertFalse(f.blocked("10.1.1.1"));
            assertFalse(f.blocked("2001:db8::1"));
            assertTrue(f.export().isEmpty());
            f.add("1.1.1.1");
            assertEquals(1, f.export().size());
        }
    }

    @Test
    public void copy() {
        try (IpFilter f = new IpFilter()) {
            f.add("10.0.0.0", "10.0.0.255");
            f.add("::1");
            try (IpFilter c = new IpFilter(f)) {
                assertTrue(c.blocked("10.0.0.7"));
                assertEquals(f.export(), c.export());
                c.clear();
                assertTrue(f.blocked("10.0.0.7"));
                assertEquals(2, f.export().size());
            }
        }
    }

    @Test
    public void wrappingNativeFilters() {
        ip_filter raw = new ip_filter();
        IpFilter w = new IpFilter(raw);
        assertTrue(w.canExport());
        assertTrue(w.export().isEmpty());
        assertSame(raw, w.swig());
        w.close();
        // the wrapper did not own the native object: it is still usable
        assertTrue(raw.empty());

        raw.add_rule(new Address("1.1.1.1").swig(), new Address("1.1.1.2").swig(), 1);
        IpFilter w2 = new IpFilter(raw);
        assertFalse(w2.canExport());
        try {
            w2.export();
            fail();
        } catch (IllegalStateException expected) {
        }
        // adding to it still blocks natively
        w2.add("3.3.3.3");
        assertTrue(w2.blocked("1.1.1.1"));
        assertTrue(w2.blocked("3.3.3.3"));
        // clear makes the ranges known again
        w2.clear();
        assertTrue(w2.canExport());
        assertFalse(w2.blocked("1.1.1.1"));
        w2.close();
        raw.delete();

        try {
            new IpFilter((ip_filter) null);
            fail();
        } catch (IllegalArgumentException expected) {
        }
    }

    @Test
    public void invalidArguments() {
        try (IpFilter f = new IpFilter()) {
            try {
                f.add("10.0.0.0", "::1");
                fail();
            } catch (IllegalArgumentException expected) {
            }
            try {
                f.add("10.0.0.9", "10.0.0.0");
                fail();
            } catch (IllegalArgumentException expected) {
            }
            try {
                f.add("not an ip", "10.0.0.0");
                fail();
            } catch (IllegalArgumentException expected) {
            }
            try {
                f.add((Address) null, new Address("1.1.1.1"), 1);
                fail();
            } catch (IllegalArgumentException expected) {
            }
            try {
                f.add(new Address("1.1.1.1"), null, 1);
                fail();
            } catch (IllegalArgumentException expected) {
            }
            try {
                f.blocked("nope");
                fail();
            } catch (IllegalArgumentException expected) {
            }
            assertTrue(f.isEmpty());
        }
    }

    @Test
    public void closedFilterThrows() {
        IpFilter f = new IpFilter();
        f.close();
        f.close(); // idempotent
        Runnable[] calls = {
                () -> f.add("1.1.1.1"),
                () -> f.blocked("1.1.1.1"),
                f::isEmpty,
                f::clear,
                f::export,
                f::canExport,
                f::swig,
                () -> new IpFilter(f),
        };
        for (Runnable c : calls) {
            try {
                c.run();
                fail();
            } catch (IllegalStateException expected) {
            }
        }
    }

    @Test
    public void notRunningSession() {
        SessionManager sm = new SessionManager();
        assertFalse(sm.isRunning());
        assertEquals(0, sm.listenPort());
        assertNull(sm.ipFilter());
        try (IpFilter f = new IpFilter()) {
            f.add("1.1.1.1");
            sm.ipFilter(f); // no-op
        }
        assertNull(sm.ipFilter());
        try {
            sm.ipFilter(null);
            fail();
        } catch (IllegalArgumentException expected) {
        }
    }

    @Test
    public void roundTripThroughARealSession() {
        try (LoopbackSession ls = LoopbackSession.start()) {
            SessionManager sm = ls.sm;
            assertTrue(sm.isRunning());
            assertTrue(sm.listenPort() > 0);

            try (IpFilter empty = sm.ipFilter()) {
                assertTrue(empty.isEmpty());
                assertTrue(empty.canExport());
                assertTrue(empty.export().isEmpty());
            }

            try (IpFilter f = new IpFilter()) {
                f.add("10.0.0.0", "10.255.255.255");
                f.add("192.168.1.0", "192.168.1.255");
                f.add("2001:db8::", "2001:db8::ffff");
                sm.ipFilter(f);
            } // the session kept its own copy

            try (IpFilter snap = sm.ipFilter()) {
                assertTrue(snap.blocked("10.20.30.40"));
                assertTrue(snap.blocked("192.168.1.77"));
                assertTrue(snap.blocked("2001:db8::42"));
                assertFalse(snap.blocked("8.8.8.8"));
                assertTrue(snap.canExport());
                List<IpFilter.Range> ex = snap.export();
                assertEquals(3, ex.size());
                assertEquals("10.0.0.0-10.255.255.255", r(ex.get(0)));
                assertEquals("192.168.1.0-192.168.1.255", r(ex.get(1)));

                // changing the snapshot does not touch the session until it is set back
                snap.add("8.8.8.0", "8.8.8.255");
                try (IpFilter again = sm.ipFilter()) {
                    assertFalse(again.blocked("8.8.8.8"));
                }
                sm.ipFilter(snap);
            }
            try (IpFilter again = sm.ipFilter()) {
                assertTrue(again.blocked("8.8.8.8"));
                assertEquals(4, again.export().size());
            }

            // asking for the native session drops the remembered ranges: can't be exported
            try (IpFilter known = sm.ipFilter()) {
                assertTrue(known.canExport());
            }
            try (IpFilter raw = new IpFilter(sm.swig().get_ip_filter())) {
                raw.add("7.7.7.7");
                sm.swig().set_ip_filter(raw.swig());
            }
            try (IpFilter again = sm.ipFilter()) {
                assertTrue(again.blocked("7.7.7.7"));
                assertFalse(again.canExport());
            }

            // an unexportable filter set through the high level API is unknown too
            try (IpFilter raw = new IpFilter(sm.swig().get_ip_filter())) {
                sm.ipFilter(raw);
            }
            try (IpFilter again = sm.ipFilter()) {
                assertTrue(again.blocked("7.7.7.7"));
                assertFalse(again.canExport());
            }

            // removing the filter
            try (IpFilter none = new IpFilter()) {
                sm.ipFilter(none);
            }
            try (IpFilter again = sm.ipFilter()) {
                assertTrue(again.isEmpty());
                assertFalse(again.blocked("10.1.1.1"));
            }
        }
    }

    @Test
    public void listenPortFollowsTheSessionLifecycle() {
        SessionManager sm;
        try (LoopbackSession ls = LoopbackSession.start()) {
            sm = ls.sm;
            assertTrue(sm.listenPort() > 0);
            try (IpFilter f = new IpFilter().add("1.1.1.1")) {
                sm.ipFilter(f);
            }
        }
        // closing the loopback session stops the manager
        assertFalse(sm.isRunning());
        assertEquals(0, sm.listenPort());
        assertNull(sm.ipFilter());
    }

    @Test
    public void aRestartedSessionHasAnEmptyFilter() {
        try (LoopbackSession ls = LoopbackSession.start()) {
            try (IpFilter f = new IpFilter().add("1.1.1.1")) {
                ls.sm.ipFilter(f);
            }
            ls.sm.stop();
            assertNull(ls.sm.ipFilter());
        }
    }
}
