package com.frostwire.jlibtorrent;

import com.frostwire.jlibtorrent.swig.*;

import java.io.File;
import java.util.ArrayList;

/**
 * Represents the file structure and piece mapping for a torrent.
 * <p>
 * {@code FileStorage} contains the list of files in a torrent and maps logical pieces
 * to physical file locations on disk. It's used both for:
 * <ul>
 *   <li><b>Inspecting torrents:</b> Querying file names, sizes, and piece mapping</li>
 *   <li><b>Creating torrents:</b> Adding files and setting piece size</li>
 *   <li><b>Modifying torrents:</b> Renaming files or remapping pieces</li>
 * </ul>
 * <p>
 * <b>Understanding Pieces and Files:</b>
 * <br/>
 * In BitTorrent, content is divided into fixed-size "pieces" (typically 16 KB to 16 MB each).
 * A piece might span across multiple files, and a file might contain data from multiple pieces.
 * FileStorage manages this mapping:
 * <pre>
 * File1 (1 MB)  |  File2 (2 MB)  |  File3 (500 KB)
 * Piece0 [====] | [===Piece1===] | [=Piece2====]
 * </pre>
 * <p>
 * <b>Reading Torrent Files:</b>
 * <pre>
 * TorrentInfo ti = new TorrentInfo(new File("download.torrent"));
 * FileStorage fs = ti.files();
 *
 * long totalSize = fs.totalSize();
 * int numFiles = fs.numFiles();
 * int pieceLength = fs.pieceLength();
 * int numPieces = fs.numPieces();
 *
 * // Iterate through files
 * for (int i = 0; i &lt; numFiles; i++) {
 *     String fileName = fs.fileName(i);
 *     long fileSize = fs.fileSize(i);
 *     int flags = fs.fileFlags(i);
 *     System.out.println(fileName + " (" + fileSize + " bytes)");
 * }
 * </pre>
 * <p>
 * <b>Creating Torrents:</b>
 * <pre>
 * FileStorage fs = new FileStorage();
 * fs.setPieceLength(262144); // 256 KB pieces
 * fs.addFile("video.mp4", 1000000000L);
 * fs.addFile("readme.txt", 5000);
 *
 * // Use this storage to create a torrent
 * TorrentBuilder tb = new TorrentBuilder(fs, ...);
 * </pre>
 * <p>
 * <b>File Path Conventions:</b>
 * Multi-file torrents have all files under a common root directory (the torrent name).
 * Single-file torrents have no root directory - the path is the file name itself.
 * <pre>
 * // Multi-file torrent
 * fs.addFile("MyTorrent/file1.txt", 1000);
 * fs.addFile("MyTorrent/subdir/file2.txt", 2000);
 *
 * // Single-file torrent
 * fs.addFile("myfile.iso", 1000000);
 * </pre>
 * <p>
 * <b>File Operations:</b>
 * <pre>
 * FileStorage fs = ti.files();
 *
 * // Get files that contain a specific piece
 * FileSlice slice = fs.mapBlock(pieceIndex, 0, pieceLength);
 * System.out.println("Piece in file: " + slice.fileIndex() + ", offset: " + slice.offset());
 *
 * // Rename a file (creates a copy for modification)
 * TorrentInfo ti2 = new TorrentInfo(ti.swig());
 * ti2.renameFile(0, "new-name.txt");
 * </pre>
 *
 * @see TorrentInfo#files() - Get FileStorage from a torrent
 * @see TorrentBuilder - For creating torrents
 * @see FileSlice - For piece-to-file mapping
 *
 * @author gubatron
 * @author aldenml
 */
public final class FileStorage {

    private final file_storage fs;
    private final torrent_info ti;

    /**
     * Wraps an existing native {@code file_storage} object. No copy is made.
     *
     * @param fs the native object to wrap
     */
    public FileStorage(file_storage fs) {
        this(fs, null);
    }

    /**
     * Used to keep the torrent info reference around.
     *
     * @param fs the native object
     * @param ti the torrent info to pin
     */
    FileStorage(file_storage fs, torrent_info ti) {
        this.fs = fs;
        this.ti = ti;
    }

    /**
     * Gives access to the native libtorrent object this class wraps.
     * <p>
     * Advanced use only: the {@code swig} package is generated code and not part of the stable API.
     *
     * @return the underlying native object
     */
    public file_storage swig() {
        return fs;
    }

    /**
     * This methods returns the internal torrent info or null
     * if it was constructed without one.
     * <p>
     * This also prevent premature garbage collection in case
     * the storage was created from a torrent info.
     *
     * @return the pinned torrent info
     */
    public torrent_info ti() {
        return ti;
    }

    /**
     * Returns true if the piece length has been initialized
     * on the file_storage. This is typically taken as a proxy
     * of whether the file_storage as a whole is initialized or
     * not.
     *
     * @return true if valid
     */
    public boolean isValid() {
        return fs.is_valid();
    }

    /**
     * Allocates space for {@code numFiles} in the internal file list. This can
     * be used to avoid reallocating the internal file list when the number
     * of files to be added is known up-front.
     *
     * @param numFiles the number of files
     */
    public void reserve(int numFiles) {
        fs.reserve(numFiles);
    }

    /**
     * Adds a file to the file storage. The {@code flags} argument sets attributes on the file.
     * The file attributes is an extension and may not work in all bittorrent clients.
     * <p>
     * If more files than one are added, certain restrictions to their paths apply.
     * In a multi-file file storage (torrent), all files must share the same root directory.
     * <p>
     * That is, the first path element of all files must be the same.
     * This shared path element is also set to the name of the torrent. It
     * can be changed by calling .
     * <p>
     * The built in functions to traverse a directory to add files will
     * make sure this requirement is fulfilled.
     *
     * @param path    the path
     * @param size    the file size
     * @param flags   the file flags
     * @param mtime   the time
     * @param symlink the symlink
     */
    public void addFile(String path, long size, file_flags_t flags, int mtime, String symlink) {
        error_code ec = new error_code();
        try {
            fs.add_file_ex(ec, path, size, flags, mtime, symlink);
            if (ec.value() != 0) {
                throw new IllegalArgumentException(ec.message());
            }
        } finally {
            ec.delete();
        }
    }

    /**
     * Adds a file to the file storage. The {@code flags} argument sets attributes on the file.
     * The file attributes is an extension and may not work in all bittorrent clients.
     * <p>
     * If more files than one are added, certain restrictions to their paths apply.
     * In a multi-file file storage (torrent), all files must share the same root directory.
     * <p>
     * That is, the first path element of all files must be the same.
     * This shared path element is also set to the name of the torrent. It
     * can be changed by calling .
     * <p>
     * The built in functions to traverse a directory to add files will
     * make sure this requirement is fulfilled.
     *
     * @param path  the path
     * @param size  the file size
     * @param flags the file flags
     * @param mtime the time
     */
    public void addFile(String path, long size, file_flags_t flags, int mtime) {
        error_code ec = new error_code();
        try {
            fs.add_file_ex(ec, path, size, flags, mtime);
            if (ec.value() != 0) {
                throw new IllegalArgumentException(ec.message());
            }
        } finally {
            ec.delete();
        }
    }

    /**
     * Adds a file to the file storage. The {@code flags} argument sets attributes on the file.
     * The file attributes is an extension and may not work in all bittorrent clients.
     * <p>
     * If more files than one are added, certain restrictions to their paths apply.
     * In a multi-file file storage (torrent), all files must share the same root directory.
     * <p>
     * That is, the first path element of all files must be the same.
     * This shared path element is also set to the name of the torrent. It
     * can be changed by calling .
     * <p>
     * The built in functions to traverse a directory to add files will
     * make sure this requirement is fulfilled.
     *
     * @param path  the path
     * @param size  the file size
     * @param flags the file flags
     */
    public void addFile(String path, long size, file_flags_t flags) {
        error_code ec = new error_code();
        try {
            fs.add_file_ex(ec, path, size, flags);
            if (ec.value() != 0) {
                throw new IllegalArgumentException(ec.message());
            }
        } finally {
            ec.delete();
        }
    }

    /**
     * Adds a file to the file storage.
     * <p>
     * If more files than one are added, certain restrictions to their paths apply.
     * In a multi-file file storage (torrent), all files must share the same root directory.
     * <p>
     * That is, the first path element of all files must be the same.
     * This shared path element is also set to the name of the torrent. It
     * can be changed by calling .
     * <p>
     * The built in functions to traverse a directory to add files will
     * make sure this requirement is fulfilled.
     *
     * @param p
     * @param size the size in bytes
     */
    public void addFile(String p, long size) {
        error_code ec = new error_code();
        try {
            fs.add_file_ex(ec, p, size);
            if (ec.value() != 0) {
                throw new IllegalArgumentException(ec.message());
            }
        } finally {
            ec.delete();
        }
    }


    /**
     * Returns a list of {@link com.frostwire.jlibtorrent.FileSlice} objects representing the portions of
     * files the specified piece index, byte offset and size range overlaps.
     * <p>
     * This is the inverse mapping of .
     *
     * @param piece the piece index, counted from 0
     * @param offset the offset in bytes
     * @param size the size in bytes
     * @return a list of {@link com.frostwire.jlibtorrent.FileSlice} objects representing the portions of files the specified piece index, byte offset and size range overlaps
     */
    public ArrayList<FileSlice> mapBlock(int piece, long offset, int size) {
        return mapBlock(fs.map_block(piece, offset, size));
    }

    /**
     * Returns a {@link com.frostwire.jlibtorrent.PeerRequest} representing the
     * piece index, byte offset and size the specified file range overlaps.
     * This is the inverse mapping of .
     * <p>
     * Note that the  return type
     * is meant to hold bittorrent block requests, which may not be larger
     * than 16 kiB. Mapping a range larger than that may return an overflown
     * integer.
     *
     * @param file the file index, counted from 0
     * @param offset the offset in bytes
     * @param size the size in bytes
     * @return a {@link com.frostwire.jlibtorrent.PeerRequest} representing the piece index, byte offset and size the specified file range overlaps
     */
    public PeerRequest mapFile(int file, long offset, int size) {
        return new PeerRequest(fs.map_file(file, offset, size));
    }

    /**
     * Returns the number of files in the file_storage.
     *
     * @return the number of files in the file_storage
     */
    public int numFiles() {
        return fs.num_files();
    }

    /**
     * Returns the total number of bytes all the files in this torrent spans.
     *
     * @return the total number of bytes all the files in this torrent spans
     */
    public long totalSize() {
        return fs.total_size();
    }

    /**
     * Returns the number of pieces in the torrent.
     *
     * @return the number of pieces in the torrent
     */
    public int numPieces() {
        return fs.num_pieces();
    }

    /**
     * Set the number of pieces in the torrent.
     *
     * @param n the number
     */
    public void numPieces(int n) {
        fs.set_num_pieces(n);
    }

    /**
     * Get the size of each piece in this torrent. This size is typically an even power
     * of 2. It doesn't have to be though. It should be divisible by 16kiB however.
     * <p>
     * Unit: bytes.
     *
     * @return the piece length in bytes
     */
    public int pieceLength() {
        return fs.piece_length();
    }

    /**
     * Set the size of each piece in this torrent. This size is typically an even power
     * of 2. It doesn't have to be though. It should be divisible by 16kiB however.
     * <p>
     * Unit: bytes.
     *
     * @param l the length in bytes
     */
    public void pieceLength(int l) {
        fs.set_piece_length(l);
    }

    /**
     * Returns the piece size of {@code index}. This will be the same as ,
     * except for the last piece, which may be shorter.
     *
     * @param index the index, counted from 0
     * @return the piece size of index
     */
    public int pieceSize(int index) {
        return fs.piece_size(index);
    }

    /**
     * Get the name of this torrent. For multi-file torrents, this is also
     * the name of the root directory all the files are stored in.
     *
     * @return the name of this torrent
     */
    public String name() {
        return fs.name();
    }

    /**
     * Set the name of this torrent. For multi-file torrents, this is also
     * the name of the root directory all the files are stored in.
     *
     * @param name the name
     */
    public void name(String name) {
        fs.set_name(name);
    }


    /**
     * returns the full path to a file.
     *
     * @param index the index, counted from 0
     * @param savePath
     * @return the full path to a file
     */
    public String filePath(int index, String savePath) {
        // not calling the corresponding swig function because internally,
        // the use of the function GetStringUTFChars does not consider the case of
        // a copy not made
        return savePath + File.separator + fs.file_path(index);
    }

    /**
     * Returns the full path to a file.
     *
     * @param index the file index
     * @return the full path
     */
    public String filePath(int index) {
        return fs.file_path(index);
    }

    /**
     * Returns only the name of the file, whereas
     *  returns the path (inside the torrent file) with
     * the filename appended.
     *
     * @param index the file index
     * @return the file name
     */
    public String fileName(int index) {
        return fs.file_name_ex(index);
    }

    /**
     * returns the size of a file.
     *
     * @param index the index, counted from 0
     * @return the size of a file
     */
    public long fileSize(int index) {
        return fs.file_size(index);
    }

    /**
     * returns true if the file at the given
     * index is a pad-file.
     *
     * @param index the index, counted from 0
     * @return true if the file at the given index is a pad-file
     */
    public boolean padFileAt(int index) {
        return fs.pad_file_at(index);
    }

    /**
     * returns the byte offset within the torrent file
     * where this file starts. It can be used to map the file to a piece
     * index (given the piece size).
     *
     * @param index the index, counted from 0
     * @return the byte offset within the torrent file where this file starts
     */
    public long fileOffset(int index) {
        return fs.file_offset(index);
    }

    /**
     * The path of every file of the torrent, relative to the save path, in file index order.
     *
     * @return the file paths
     */
    public ArrayList<String> paths() {
        string_vector v = fs.file_paths_ex();
        int size = (int) v.size();
        ArrayList<String> l = new ArrayList<>(size);

        for (int i = 0; i < size; i++) {
            l.add(v.get(i));
        }

        return l;
    }

    /**
     * This file is a pad file. The creator of the
     * torrent promises the file is entirely filled with
     * zeroes and does not need to be downloaded. The
     * purpose is just to align the next file to either
     * a block or piece boundary.
     */
    public static final file_flags_t FLAG_PAD_FILE = file_storage.flag_pad_file;

    /**
     * This file is hidden (sets the hidden attribute
     * on windows).
     */
    public static final file_flags_t FLAG_HIDDEN = file_storage.flag_hidden;

    /**
     * This file is executable (sets the executable bit
     * on posix like systems).
     */
    public static final file_flags_t FLAG_EXECUTABLE = file_storage.flag_executable;

    /**
     * This file is a symlink. The symlink target is
     * specified in a separate field
     */
    public static final file_flags_t FLAG_SYMLINK = file_storage.flag_symlink;

    /**
     * Returns a bitmask of flags from {@link file_flags_t} that apply
     * to file at {@code index}.
     *
     * @param index the index, counted from 0
     * @return the flags
     */
    public file_flags_t fileFlags(int index) {
        return fs.file_flags(index);
    }

    /**
     * Returns true if the file at the specified index has been renamed to
     * have an absolute path, i.e. is not anchored in the save path of the
     * torrent.
     *
     * @param index the index, counted from 0
     * @return true if the file at the specified index has been renamed to have an absolute path, i.e. is not anchored in the save path of the torrent
     */
    public boolean fileAbsolutePath(int index) {
        return fs.file_absolute_path(index);
    }

    /**
     * Returns the index of the file at the given offset in the torrent.
     *
     * @param offset the offset in bytes
     * @return the index of the file at the given offset in the torrent
     */
    public int fileIndexAtOffset(long offset) {
        return fs.file_index_at_offset(offset);
    }

    static ArrayList<FileSlice> mapBlock(file_slice_vector v) {
        int size = (int) v.size();

        ArrayList<FileSlice> l = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            l.add(new FileSlice(v.get(i)));
        }

        return l;
    }
}
