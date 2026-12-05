# API ergonomics: replacing `swig()` in FrostWire

This is the result of an audit of how FrostWire (`common/src/main`, `desktop/src/main`, `android/src/main`, build
directories excluded, measured 2026-12-05) uses jlibtorrent, and the plan to stop reaching into the generated `swig`
package. Phase B refactors FrostWire mechanically from the tables below. Everything listed as "new" is in jlibtorrent
2.1.3.2 (unreleased) and is additive: no existing signature changed.

Totals: 90 `.swig()` calls (common 38, desktop 47, android 5) and 48 `import com.frostwire.jlibtorrent.swig.*`
lines (plus 3 wildcard imports of the whole package: `BTEngine`, `TorrentUtil`, `CreateTorrentDialog`) in 26 files.

Rules followed by the new methods: Java types only (`String`, `int`, `long`, `boolean`, `List`, enums), no
`vector`/`pair`/`sha1_hash` in the signature, `AutoCloseable` where the object owns native memory, no raw
`swigValue()` integers, javadoc on everything (the `javadocCoverage` gate has a baseline of 0).

## 1. `.swig()` call sites by what they are used for

| # | Count | What FrostWire does | Where | Replace with | Status |
|---|------:|---------------------|-------|--------------|--------|
| 1 | 22 | `AlertType.X.swig()` to build the `int[]` of `AlertListener.types()` | `BTEngine`, `BTDownload`, `InstallerUpdater` | `AlertType.codes(AlertType.ADD_TORRENT, ...)` | new |
| 2 | 23 | `Priority.X.swig()` / `priority.swig()` to get the 0..7 level for tables, labels, marks | `TransferDetailFilesTableMediator`, `PiecePriorityMenu`, `PiecePriorities`, `BTDownloadItem`, `TransferDetailPieces`, Android `PieceDetailsPanel`, `TransferDetailPiecesFragment` | `Priority.value()`; the inverse is `Priority.fromValue(int)` | new |
| 3 | 14 | `engine.swig().get_ip_filter()` / `set_ip_filter()`, plus `ip_filter.add_rule(address, address, flags)` and `error_code` parsing of the range ends | `IPFilterPaneItem` (6), `IPFilterAddTool`, `IPFilterImportTool`, `IPFilterClearTool`, `IPFilterRangeValidator` | `IpFilter` (AutoCloseable): `engine.ipFilter()`, `engine.ipFilter(IpFilter)`, `filter.block(String first, String last)` (throws `IllegalArgumentException` on a bad address, no `error_code`), `filter.addRule(first, last, blocked)`, `filter.isBlocked(String)`, `new IpFilter()` for the empty filter; `Address.isValid(String)` where only validation is needed | new |
| 4 | 7 | `engine.swig() != null` / `== null` to ask "is the session running" | `VPNs`, `SettingsAdapter`, `VPNDropProtectionTool`, `LibtorrentSeederEndpointProvider`, `TransferManager`, `EngineForegroundService`, `IPFilter*Tool` | `SessionManager.isRunning()` (already existed) | existing |
| 5 | 1 | `engine.swig().listen_port()` | `LibtorrentSeederEndpointProvider` | `SessionManager.listenPort()` (-1 when stopped); `SessionHandle.getListenPort()` already existed | new |
| 6 | 7 | `Entry.swig()`, `ti.toEntry().swig()`, `entry.dict().put(KEY, ...)`, `new entry(String)`, `entry.bencode()` + `Vectors.byte_vector2bytes` | `BTEngine`, `BTDownload`, `BTInfoAdditionalMetadataHolder`, `CreateTorrentDialog` | `Entry`: `entry.dictionary().put(key, new Entry(value))` (map is backed by the entry), `Entry.fromMap(map)`, `entry.bencode()` returns `byte[]`, `Entry.bdecode(byte[])`, `TorrentInfo.toEntry()`. `CreateTorrentDialog` can pass `Entry`/`Map` values straight to `Entry.fromMap()`, which converts recursively | existing |
| 7 | 3 | `sp.swig().has_val(settings_pack.X.swigValue())` ("did the Options window touch this setting") | `BTEngine.applySettings` | `SettingsPack.hasAllowI2pMixed()`, `hasI2pHostname()`, `hasI2pPort()` (and `hasValue(int)` for the rest) | new |
| 8 | 1 | `params.swig().getSettings()` then raw `set_str/set_int/set_bool(...swigValue())` (about 25 more lines of raw keys in `BTEngine.start()`) | `BTEngine.start` | `params.getSettings()` returns a `SettingsPack`; then `listenInterfaces()`, `maxRetryPortBind()`, `setDhtBootstrapNodes()`, `activeLimit()`, `stopTrackerTimeout()`, `alertQueueSize()`, `setEnableDht()`, `enableIpNotifier()`, `setPeerFingerprint(String)`, `userAgent()`, and the I2P setters of row 12 | new (all but the ones that already existed) |
| 9 | 1 | write the session state, add an app key, bencode (`session.session_state()`, `session_params.write_session_params(..., save_state_flags_t.all())`) | `BTEngine.saveState` | `SessionManager.saveStateEntry()` returns an `Entry`; `entry.dictionary().put(key, new Entry(value))`, `entry.bencode()` | new |
| 10 | 1 | `handle.swig().connect_peer(peer.swig())` | `BTEngine.download(magnet)` | `TorrentHandle.connectPeer(TcpEndpoint)`; `connectPeer(Sha256Hash)` for an I2P destination | new |
| 11 | 1 | `get_peer_info(peer_info_vector)` and `get_i2p_destination().to_bytes()` to show I2P peers | `I2pAwarePeerInfo` | `TorrentHandle.peerInfo()` (list of `PeerInfo`) with `PeerInfo.isI2p()`, `i2pDestination()` and `i2pAddress()` (the `<base32>.b32.i2p` address, so FrostWire's `I2pAddress.fromDestinationHash` can go) | new |
| 12 | 1 | `new InfoHash(handle.swig().info_hashes())` | `BTEngine` | `TorrentHandle.infoHashes()` | new |
| 13 | 1 | `torrentAlert.swig().getHandle()` as the routing key of the alert router (`TorrentAlertRouter.NATIVE_HANDLES` with `id()` and `op_eq`) | `BTEngine`, `TorrentAlertRouter` | `torrentAlert.handle()` (a `TorrentHandle`), keyed with `TorrentHandle.id()`; `equals()`/`hashCode()` now compare by torrent | new |
| 14 | 1 | `a.swig().op_eq(b.swig())` handle equality | Android `AndroidShareVisibility` | `a.equals(b)` | new |
| 15 | 1 | `add_torrent_params.write_resume_data(alert.swig().getParams())` | `BTDownload` | `AddTorrentParams.writeResumeData(alert.params())` returns an `Entry` | existing |
| 16 | 2 | `info.swig().delete()` to free a `TorrentInfo` right away | `MeshTorrentMetadataFetcher`, `IceBridgeMirror` | `try (TorrentInfo info = ...) {}` / `info.close()` | new |
| 17 | 1 | `ti.swig() != null` | `BTDownload` | `ti != null` (a `TorrentInfo` always wraps a native object) | existing |
| 18 | 2 | `new info_hash_t(v2.swig())` / `new info_hash_t(v1.swig())` | `TorrentUtil.infoHashTFromTorrentInfo` | `new InfoHash(sha1)`, `new InfoHash(sha256)`, `new InfoHash(sha1, sha256)`; or `TorrentInfo.infoHashes()` | new |
| 19 | 1 | `endPoint.swig()` to read `announce_infohash` scrape counters and fails | `TransferDetailTrackers` | `AnnounceEntry.scrapeComplete()`, `scrapeIncomplete()`, `scrapeDownloaded()`, `isWorking()` (the max over endpoints and v1/v2, what the dialog computes by hand) | new |
| 20 | 1 | `entryFromMap(...).swig()` | `CreateTorrentDialog` | covered by row 6 | existing |

Total: 90.

## 2. Other uses of generated types (no `.swig()` call, but an `import ...swig.*`)

These do not appear in the count above and are the other half of the work: the 48 imports.

| Type(s) | Files | What for | Replace with | Status |
|---------|------:|----------|--------------|--------|
| `settings_pack` (`int_types`/`string_types`/`bool_types` with `.swigValue()`, `proxy_type_t`) | `BTEngine`, `EngineSettings`, `ProxyPaneItem` (about 45 lines) | I2P and proxy configuration | `SettingsPack.i2pHostname(String)`, `i2pPort(int)`, `allowI2pMixed(boolean)`, `i2pInboundQuantity`, `i2pOutboundQuantity`, `i2pInboundLength`, `i2pOutboundLength` (+ `...LengthVariance`), `proxyType(ProxyType)`, `proxyHostname`, `proxyPort`, `proxyUsername`, `proxyPassword`, `proxyHostnames`, `proxyPeerConnections`, `proxyTrackerConnections`, `userAgent`. Each has a getter of the same name. `ProxyType` is the enum (`NONE`, `SOCKS4`, `SOCKS5`, `SOCKS5_PW`, `HTTP`, `HTTP_PW`) with `needsAuthentication()` | new |
| `torrent_flags_t` and `libtorrent.getI2p_torrent()` | `TorrentNetworkFlags`, `BTEngine`, `TorrentFetcherDownload` | the I2P flag, `and_().nonZero()` tests | `TorrentFlags.I2P_TORRENT` (so `TorrentNetworkFlags` can go), `TorrentHandle.hasFlag(flag)`, `TorrentHandle.isI2pTorrent()`, `TorrentFlags.has(flags, flag)`; for the new per-torrent networks `PeerNetworks` with `AddTorrentParams.peerNetworks(PeerNetworks)` and `TorrentHandle.peerNetworks()` | new |
| `libtorrent.version()`, `libtorrent.generate_fingerprint()`, `libtorrent_jni.version()` | `BTEngine`, desktop `Main` | version string, peer id prefix, forcing the native load | `LibTorrent.version()`, `SessionManager.peerFingerprint("FW")` (now public), `LibTorrent.jlibtorrentVersion()` | existing / widened |
| `libtorrent.write_torrent_file(params, allow_missing_piece_layer)` | `BTInfoAdditionalMetadataHolder` | read the info dictionary of session metadata, which has no v2 piece layers | `TorrentInfo.toEntry(true)` | new |
| `create_torrent`, `create_flags_t`, `create_file_entry_vector`, `add_files_listener`, `set_piece_hashes_listener`, `libtorrent.list_files_ex`, `set_piece_hashes_posix_disk_io` | desktop `TorrentUtil`, `CreateTorrentDialog`, `CreateTorrentTool`, Android `TorrentUtils` | creating torrents with a file filter and progress | `TorrentBuilder` already wraps all of it: `path`, `pieceSize`, `flags(TorrentBuilder.V1_ONLY / V2_ONLY / MODIFICATION_TIME / SYMLINKS / CANONICAL_FILES / NO_ATTRIBUTES)`, `comment`, `creator`, `addTracker`, `addUrlSeed`, `setPrivate`, `Listener.accept(String)` (file filter) and `Listener.progress(int, int)`, `generate()` returns a `Result` with `entry()`. `NO_ATTRIBUTES` is new. Phase B must check two behaviours against the dialog: automatic piece size (`0`) and the web seed probe | existing + 1 new constant |
| `error_code` | create-torrent errors, filter parsing (5 files) | error reporting | `IllegalArgumentException` / `IllegalStateException` from the Java methods; `ErrorCode` is the value class in alerts | existing |
| `address`, `ip_filter` | `IPFilterPaneItem` and the IP filter tools | range parsing | rows 3 above | new |
| `add_torrent_params`, `tcp_endpoint_vector` | `BTDownload`, `LibTorrentMagnetDownloader` | `params.get_peers()`, resume data | `AddTorrentParams.peers()` (a `List<TcpEndpoint>`), `writeResumeData`, new `AddTorrentParams.readResumeData(byte[])` | existing + 1 new |
| `string_vector`, `string_entry_map`, `entry` | `BTDownload` | extra data in resume data | `Entry.fromMap(Map)`, `Entry.dictionary()` | existing |
| `info_hash_t` | `TorrentUtil`, `CopyMagnetMenuAction`, `MeshTorrentMetadataFetcher` | info-hashes | `InfoHash` (constructors above), `TorrentInfo.infoHashes()` | new |
| `torrent_handle` | `TorrentAlertRouter` | routing key | `TorrentHandle` (`id()`, `equals()`) | new |
| `peer_info`, `peer_info_vector` | `I2pAwarePeerInfo` | row 11 | `TorrentHandle.peerInfo()`, `PeerInfo.i2pAddress()` | new |

## 3. What stays low level, and why

| Use | Why it stays |
|-----|--------------|
| Android `AndroidPlatform`: `posix_wrapper`, `posix_stat_t`, `libtorrent.set_posix_wrapper` | A platform hook: libtorrent calls back into Java for `stat`, `open` and friends on Android. It is a native callback interface, not data; wrapping it in a Java type would only rename it. It exists once, in one file. |
| Android `NotifiedStorage`: `bloom_filter_256`, `sha1_hash`, `byte_vector` | A native bloom filter used as a compact "seen" set. jlibtorrent has no Java wrapper for `bloom_filter_256`; FrostWire could replace it with its own filter. Only worth a wrapper if a second user appears. |
| `libtorrent_jni.version()` in desktop `Main` | Only forces the native library to load at startup; `LibTorrent.version()` does the same and is the replacement, so it does not stay (row above). |

## 4. Order for phase B

1. Rows 1, 2, 4, 5 of section 1 and the `settings_pack` and `torrent_flags_t` rows of section 2: pure renames,
   about 100 lines, no behaviour change.
2. IP filter (row 3): replace the six blocks in `IPFilterPaneItem` and the three tools by `IpFilter`; delete the
   `error_code` parsing.
3. `TorrentAlertRouter`, `BTEngine`, `BTDownload` (rows 6 to 19): the alert key becomes `TorrentHandle`.
4. Torrent creation: move `TorrentUtil` and `CreateTorrentDialog` to `TorrentBuilder`, then Android `TorrentUtils`.
5. After this, only `AndroidPlatform` and `NotifiedStorage` import the `swig` package.

New tests for every addition: `JavaFriendlyApiTest` and `PeerNetworksTest`.
