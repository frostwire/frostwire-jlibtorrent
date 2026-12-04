package com.frostwire.jlibtorrent;

import com.frostwire.jlibtorrent.swig.*;

import java.io.UnsupportedEncodingException;
import java.util.ArrayList;
import java.util.List;

/**
 * Utility methods for converting between Java and native C++ vector types.
 * <p>
 * {@code Vectors} provides static helper functions to convert between Java collections and
 * SWIG-generated native vector wrappers. These conversions are essential for interoperability
 * between jlibtorrent's Java API and the underlying libtorrent C++ library.
 * <p>
 * <b>Understanding Vector Conversions:</b>
 * <br/>
 * The native libtorrent library uses C++ vectors (std::vector) for collections. SWIG generates
 * Java wrapper classes for these types (e.g., {@code byte_vector}, {@code string_vector}).
 * This utility class converts between Java native types and SWIG-wrapped vectors:
 * <ul>
 *   <li><b>Byte Vectors:</b> Convert between {@code byte[]}, {@code String}, and native vectors</li>
 *   <li><b>Int Vectors:</b> Convert between {@code int[]}, lists, and native vectors</li>
 *   <li><b>Long Vectors:</b> Convert between {@code long[]}, lists, and native vectors</li>
 *   <li><b>String Vectors:</b> Convert between {@code List<String>} and native vectors</li>
 *   <li><b>Byte Arrays:</b> Convert between fixed-size arrays (32, 64 bytes) and native arrays</li>
 * </ul>
 * <p>
 * <b>Byte Array Conversions:</b>
 * <pre>
 * // Convert native byte_vector to Java byte array
 * byte_vector nativeVec = ...; // From libtorrent
 * byte[] javaArray = Vectors.byte_vector2bytes(nativeVec);
 *
 * // Convert Java byte array to native byte_vector
 * byte[] data = new byte[] {1, 2, 3, 4, 5};
 * byte_vector nativeVec = Vectors.bytes2byte_vector(data);
 *
 * // Batch conversion (more efficient for large arrays)
 * byte_vector source = ...;
 * byte[] destination = new byte[1024];
 * Vectors.byte_vector2bytes(source, destination);
 * </pre>
 * <p>
 * <b>Integer Vector Conversions:</b>
 * <pre>
 * // Convert native int_vector to Java int array
 * int_vector nativeVec = ...; // From libtorrent
 * int[] javaArray = Vectors.int_vector2ints(nativeVec);
 *
 * // Convert native int64_vector to Java long array
 * int64_vector nativeLongVec = ...;
 * long[] javaArray = Vectors.int64_vector2longs(nativeLongVec);
 * </pre>
 * <p>
 * <b>String Vector Conversions:</b>
 * <pre>
 * // Convert native string_vector to Java List<String>
 * string_vector nativeVec = ...; // From libtorrent
 * java.util.List&lt;String&gt; stringList = Vectors.string_vector2list(nativeVec);
 *
 * for (String str : stringList) {
 *     System.out.println(\"String: \" + str);
 * }
 * </pre>
 * <p>
 * <b>String Encoding Conversions:</b>
 * <pre>
 * // Convert byte_vector to String with specific encoding
 * byte_vector data = ...; // From libtorrent
 *
 * // UTF-8 encoding (supports international characters)
 * String utf8String = Vectors.byte_vector2utf8(data);
 *
 * // ASCII encoding (7-bit ASCII only)
 * String asciiString = Vectors.byte_vector2ascii(data);
 *
 * // Custom encoding
 * String customString = Vectors.byte_vector2string(data, \"ISO-8859-1\");
 *
 * // Reverse: convert String to byte_vector
 * String text = \"Hello, World!\";
 * byte_vector utf8Vec = Vectors.ascii2byte_vector(text);\n * byte_vector customVec = Vectors.string2byte_vector(text, \"UTF-8\");
 * </pre>
 * <p>
 * <b>Fixed-Size Byte Array Conversions:</b>
 * <pre>
 * // Convert 32-byte fixed array (e.g., SHA-256 hash)
 * byte[] hash32 = new byte[32];\n * // ... populate hash ...\n * byte_array_32 nativeArray = Vectors.bytes2byte_array_32(hash32);
 *
 * // Convert back
 * byte_array_32 native = ...;
 * byte[] javaArray = Vectors.byte_array2bytes(native);\n *
 * // 64-byte fixed array (e.g., Ed25519 keypair)
 * byte_array_64 keyPair = Vectors.bytes2byte_array_64(new byte[64]);
 * byte[] javaKeyPair = Vectors.byte_array2bytes(keyPair);
 * </pre>
 * <p>
 * <b>Byte Span Conversions (Const References):</b>
 * <pre>
 * // byte_const_span is a read-only reference to byte data
 * byte_const_span constSpan = ...;  // From libtorrent
 * byte[] data = Vectors.byte_span2bytes(constSpan);\n * System.out.println(\"Data size: \" + data.length);
 * </pre>
 * <p>
 * <b>Creating New Native Vectors:</b>
 * <pre>
 * // Create a zero-initialized native byte_vector
 * int size = 1024;
 * byte_vector nativeVec = Vectors.new_byte_vector(size);
 *
 * // Now you can pass it to libtorrent functions that populate it
 * libtorrent.some_function_that_fills_vector(nativeVec);
 *
 * // Convert result back to Java array
 * byte[] result = Vectors.byte_vector2bytes(nativeVec);
 * </pre>
 * <p>
 * <b>Common Use Cases in jlibtorrent:</b>
 * <pre>
 * // Creating a torrent (converting file hashes)
 * java.util.List&lt;String&gt; hashes = ...;
 * string_vector nativeHashes = new string_vector();
 * for (String hash : hashes) {
 *     nativeHashes.add(hash);
 * }
 *
 * // Reading session statistics
 * int64_vector statsVec = session.get_stats();
 * long[] stats = Vectors.int64_vector2longs(statsVec);
 *
 * // Processing piece hashes
 * byte_const_span pieceHashes = torrentInfo.pieces();
 * byte[] hashes = Vectors.byte_span2bytes(pieceHashes);
 * </pre>
 * <p>
 * <b>Performance Notes:</b>
 * <ul>
 *   <li>Conversions create new Java objects; reuse arrays when possible for efficiency</li>
 *   <li>Batch conversion methods (e.g., {@code byte_vector2bytes(source, dest)}) avoid creating temporary arrays</li>
 *   <li>String encoding conversions have overhead; cache results if used repeatedly</li>
 *   <li>Native vectors are garbage-collected when no longer referenced</li>
 *   <li>Prefer UTF-8 for international text; ASCII for simple byte data</li>
 * </ul>
 * <p>
 * <b>Important Notes:</b>
 * <ul>
 *   <li>String conversions null-terminate at first zero byte (C string convention)</li>
 *   <li>Fixed-size arrays must be exact size (32 or 64 bytes) or conversion will fail</li>
 *   <li>SWIG-generated types are from {@code com.frostwire.jlibtorrent.swig} package</li>
 *   <li>These utilities are internal to jlibtorrent; direct use is rare in application code</li>
 * </ul>
 *
 * @see com.frostwire.jlibtorrent.swig.byte_vector - Native byte vector type
 * @see com.frostwire.jlibtorrent.swig.string_vector - Native string vector type
 * @see java.util.List - Standard Java collection type
 * @see java.nio.ByteBuffer - Alternative for byte data manipulation
 *
 * @author gubatron
 * @author aldenml
 */
public final class Vectors {

    private Vectors() {
    }

    /**
     * Copies a native byte vector into a new Java array. The vector is left untouched.
     *
     * @param v the native vector
     * @return the bytes
     */
    public static byte[] byte_vector2bytes(byte_vector v) {
        // one JNI call (frostwire/frostwire-jlibtorrent#338)
        byte[] arr = new byte[(int) v.size()];
        v.copy_to(arr);
        return arr;
    }


    /**
     * Copies a vector a native call returned into a Java array and frees the vector's native memory.
     * Use it for results nothing else keeps, e.g. {@code byte_vector2bytesAndDelete(e.bencode())}:
     * SWIG proxies are only freed by {@code delete()} (frostwire/frostwire-jlibtorrent#337).
     * {@code delete()} frees nothing for a vector the proxy doesn't own, so it is safe on references
     * too, as long as the vector isn't used afterwards.
     */
    public static byte[] byte_vector2bytesAndDelete(byte_vector v) {
        try {
            return byte_vector2bytes(v);
        } finally {
            v.delete();
        }
    }

    /**
     * Copies a native byte vector into an existing Java array.
     *
     * @param v the native vector
     * @param arr the destination, at least as long as the vector
     */
    public static void byte_vector2bytes(byte_vector v, byte[] arr) {
        v.copy_to(arr);
    }

    /**
     * Copies a Java array into a new native byte vector. The caller owns the vector and should call {@code delete()} on it when done.
     *
     * @param arr the bytes
     * @return the new native vector
     */
    public static byte_vector bytes2byte_vector(byte[] arr) {
        byte_vector v = new byte_vector();
        v.assign_bytes(arr);  // one JNI call (frostwire/frostwire-jlibtorrent#338)
        return v;
    }

    /**
     * Copies a Java array into an existing native byte vector, element by element; the vector must already be at least as long as the array.
     *
     * @param arr the bytes
     * @param v the destination native vector
     */
    public static void bytes2byte_vector(byte[] arr, byte_vector v) {
        for (int i = 0; i < arr.length; i++) {
            v.set(i, arr[i]);
        }
    }

    /**
     * Copies a native int vector into a new Java array.
     *
     * @param v the native vector
     * @return the values
     */
    public static int[] int_vector2ints(int_vector v) {
        int size = (int) v.size();
        int[] arr = new int[size];

        for (int i = 0; i < size; i++) {
            arr[i] = v.get(i);
        }

        return arr;
    }

    /**
     * Copies a native 64 bit integer vector into a new Java array.
     *
     * @param v the native vector
     * @return the values
     */
    public static long[] int64_vector2longs(int64_vector v) {
        int size = (int) v.size();
        long[] arr = new long[size];

        for (int i = 0; i < size; i++) {
            arr[i] = v.get(i);
        }

        return arr;
    }

    /**
     * Copies a native read-only byte span into a new Java array.
     *
     * @param v the native span
     * @return the bytes
     */
    public static byte[] byte_span2bytes(byte_const_span v) {
        int size = (int) v.size();
        byte[] arr = new byte[size];

        for (int i = 0; i < size; i++) {
            arr[i] = v.get(i);
        }

        return arr;
    }

    /**
     * Creates a native byte vector of the given length, filled with zeros.
     *
     * @param size the length in bytes
     * @return the new native vector, to be {@code delete()}d by the caller
     */
    public static byte_vector new_byte_vector(int size) {
        byte_vector v = new byte_vector();
        byte z = (byte) 0;
        for (int i = 0; i < size; i++) {
            v.add(z);
        }

        return v;
    }

    /**
     * Copies a native string vector into a new list.
     *
     * @param v the native vector
     * @return the strings
     */
    public static List<String> string_vector2list(string_vector v) {
        int size = (int) v.size();
        ArrayList<String> l = new ArrayList<>(size);

        for (int i = 0; i < size; i++) {
            l.add(v.get(i));
        }

        return l;
    }

    /**
     * Decodes a native byte vector as text, stopping at the first zero byte (a C string).
     *
     * @param v the native vector
     * @param encoding the name of the character set, such as {@code "UTF-8"}
     * @return the text, empty if the vector starts with a zero byte
     * @throws RuntimeException if the encoding is not supported
     */
    public static String byte_vector2string(byte_vector v, String encoding) {
        byte[] arr = Vectors.byte_vector2bytes(v);

        int n = 0;
        for (; n < arr.length && arr[n] != 0; ) {
            n++;
        }

        if (n == 0) {
            return "";
        }

        try {
            return new String(arr, 0, n, encoding);
        } catch (UnsupportedEncodingException e) {
            throw new RuntimeException(e);
        }
    }

    /**
     * Decodes a native byte vector as US-ASCII text, stopping at the first zero byte.
     *
     * @param v the native vector
     * @return the text
     */
    public static String byte_vector2ascii(byte_vector v) {
        return byte_vector2string(v, "US-ASCII");
    }

    /**
     * Decodes a native byte vector as UTF-8 text, stopping at the first zero byte.
     *
     * @param v the native vector
     * @return the text
     */
    public static String byte_vector2utf8(byte_vector v) {
        return byte_vector2string(v, "UTF-8");
    }

    /**
     * Encodes text into a new native byte vector. The caller owns the vector.
     *
     * @param s the text
     * @param encoding the name of the character set, such as {@code "UTF-8"}
     * @return the new native vector
     * @throws RuntimeException if the encoding is not supported
     */
    public static byte_vector string2byte_vector(String s, String encoding) {
        try {
            byte[] arr = s.getBytes(encoding);
            return bytes2byte_vector(arr);
        } catch (UnsupportedEncodingException e) {
            throw new RuntimeException(e);
        }
    }

    /**
     * Encodes text as US-ASCII into a new native byte vector. The caller owns the vector.
     *
     * @param s the text
     * @return the new native vector
     */
    public static byte_vector ascii2byte_vector(String s) {
        return string2byte_vector(s, "US-ASCII");
    }

    /**
     * Copies the first 32 bytes of a Java array into a new native array.
     *
     * @param arr at least 32 bytes
     * @return the new native array
     */
    public static byte_array_32 bytes2byte_array_32(byte[] arr) {
        byte_array_32 v = new byte_array_32();

        for (int i = 0; i < 32; i++) {
            v.set(i, arr[i]);
        }

        return v;
    }

    /**
     * Copies a native 32 byte array into a new Java array.
     *
     * @param v the native array
     * @return the 32 bytes
     */
    public static byte[] byte_array2bytes(byte_array_32 v) {
        int size = (int) v.size();
        byte[] arr = new byte[size];

        for (int i = 0; i < size; i++) {
            arr[i] = v.get(i);
        }

        return arr;
    }

    /**
     * Copies a native 64 byte array into a new Java array.
     *
     * @param v the native array
     * @return the 64 bytes
     */
    public static byte[] byte_array2bytes(byte_array_64 v) {
        int size = (int) v.size();
        byte[] arr = new byte[size];

        for (int i = 0; i < size; i++) {
            arr[i] = v.get(i);
        }

        return arr;
    }

    /**
     * Copies the first 64 bytes of a Java array into a new native array.
     *
     * @param arr at least 64 bytes
     * @return the new native array
     */
    public static byte_array_64 bytes2byte_array_64(byte[] arr) {
        byte_array_64 v = new byte_array_64();

        for (int i = 0; i < 64; i++) {
            v.set(i, arr[i]);
        }

        return v;
    }
}
