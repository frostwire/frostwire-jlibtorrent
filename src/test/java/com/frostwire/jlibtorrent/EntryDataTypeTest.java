package com.frostwire.jlibtorrent;

import com.frostwire.jlibtorrent.swig.byte_vector;
import com.frostwire.jlibtorrent.swig.entry;
import com.frostwire.jlibtorrent.swig.entry_vector;
import com.frostwire.jlibtorrent.swig.string_entry_map;

import org.junit.Test;

import static org.junit.Assert.assertSame;

/**
 * frostwire/frostwire-jlibtorrent#355: the Java names of {@code entry::data_type} must match the
 * values the native library returns. libtorrent 2.1 swapped the last two.
 */
public class EntryDataTypeTest {

    @Test
    public void anEntryWithoutAValueIsUndefined() {
        assertSame(entry.data_type.undefined_t, new entry().type());
    }

    @Test
    public void preformattedBytesArePreformatted() {
        byte_vector bytes = new byte_vector();
        bytes.add((byte) 'i');
        bytes.add((byte) '1');
        bytes.add((byte) 'e');
        assertSame(entry.data_type.preformatted_t, entry.from_preformatted_bytes(bytes).type());
    }

    @Test
    public void theOtherTypesKeepTheirNames() {
        assertSame(entry.data_type.int_t, new entry(1L).type());
        assertSame(entry.data_type.string_t, new entry("a").type());
        assertSame(entry.data_type.list_t, new entry(new entry_vector()).type());
        assertSame(entry.data_type.dictionary_t, new entry(new string_entry_map()).type());
    }
}
