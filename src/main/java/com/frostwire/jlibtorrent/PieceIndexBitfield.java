package com.frostwire.jlibtorrent;

import com.frostwire.jlibtorrent.swig.bitfield;
import com.frostwire.jlibtorrent.swig.torrent_status;

/**
 * The bitfield type stores any number of bits as a bitfield
 * in a heap allocated array.
 *
 * @author gubatron
 * @author aldenml
 */
public final class PieceIndexBitfield {

    private final bitfield f;
    private final torrent_status ts;

    /**
     * Wraps an existing native libtorrent {@code bitfield} object. No copy is made.
     *
     * @param f the native object to wrap
     */
    public PieceIndexBitfield(bitfield f) {
        this(f, null);
    }

    /**
     * Used to keep the torrent status reference around.
     *
     * @param f  the native object
     * @param ts the torrent status to pin
     */
    PieceIndexBitfield(bitfield f, torrent_status ts) {
        this.f = f;
        this.ts = ts;
    }

    /**
     * Gives access to the native libtorrent object this class wraps.
     * <p>
     * Advanced use only: the {@code swig} package is generated code and not part of the stable API.
     *
     * @return the underlying native object
     */
    public bitfield swig() {
        return f;
    }

    /**
     * This methods returns the internal torrent status or null
     * if it was constructed without one.
     * <p>
     * This also prevent premature garbage collection in case
     * the storage was created from a torrent status.
     *
     * @return the pinned torrent info
     */
    public torrent_status ts() {
        return ts;
    }

    /**
     * Reads one bit.
     *
     * @param index the bit index, counted from 0
     * @return {@code true} if the bit is set
     */
    public boolean getBit(int index) {
        return f.get_bit(index);
    }

    /**
     * Sets one bit to 0.
     *
     * @param index the bit index, counted from 0
     */
    public void clearBit(int index) {
        f.clear_bit(index);
    }

    /**
     * Sets one bit to 1.
     *
     * @param index the bit index, counted from 0
     */
    public void setBit(int index) {
        f.set_bit(index);
    }

    /**
     * Returns true if all bits in the bitfield are set.
     *
     * @return true if all bits are set
     */
    public boolean isAllSet() {
        return f.all_set();
    }

    /**
     * Whether every bit is 0.
     *
     * @return {@code true} if no bit is set
     */
    public boolean isNoneSet() {
        return f.none_set();
    }

    /**
     * Returns the size of the bitfield in bits.
     *
     * @return the size
     */
    public int size() {
        return f.size();
    }

    /**
     * Returns true if the bitfield has zero size.
     *
     * @return true if empty
     */
    public boolean isEmpty() {
        return f.empty();
    }

    /**
     * Counts the number of bits in the bitfield that are set to 1.
     *
     * @return the number of bits set
     */
    public int count() {
        return f.count();
    }

    /**
     * Finds the first bit that is set.
     *
     * @return the index of the lowest set bit, or -1 if no bit is set
     */
    public int findFirstSet() {
        return f.find_first_set();
    }

    /**
     * Finds the last bit that is not set.
     *
     * @return the index of the highest bit that is 0
     */
    public int findLastClear() {
        return f.find_last_clear();
    }

    /**
     * Set the size of the bitfield to ``bits`` length. If the bitfield is extended,
     * the new bits are initialized to ``val``.
     *
     * @param bits the number of bits
     * @param val  the bits value
     */
    public void resize(int bits, boolean val) {
        f.resize(bits, val);
    }

    /**
     * Sets the size of the bitfield. If it grows, the new bits are 0.
     *
     * @param bits the new number of bits
     */
    public void resize(int bits) {
        f.resize(bits);
    }

    /**
     * Set all bits in the bitfield to 1 (set_all) or 0 (clear_all).
     */
    public void setAll() {
        f.set_all();
    }

    /**
     * Set all bits in the bitfield to 1 (set_all) or 0 (clear_all).
     */
    public void clearAll() {
        f.clear_all();
    }

    /**
     * Make the bitfield empty, of zero size.
     */
    public void clear() {
        f.clear();
    }
}
