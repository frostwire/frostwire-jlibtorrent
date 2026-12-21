# jlibtorrent 2.1.3.5 brings libtorrent's latest security fixes and repairs hybrid torrents

We've released [jlibtorrent 2.1.3.5](https://github.com/frostwire/frostwire-jlibtorrent/releases/tag/release%2F2.1.3.5), the Java bindings for the BitTorrent engine behind FrostWire. It moves libtorrent to the newest commit of its 2.1 branch (`d18bf4287`). That's 41 upstream commits since [2.1.3.4](https://blog.frostwire.com/2026/12/16/jlibtorrent-2-1-3-4/), mostly security hardening. **We recommend upgrading**, especially if your app uses SSL torrents, a SOCKS5 proxy, UDP trackers or I2P.

The Java API did not change, so this is a drop-in upgrade. As always, the Java jar and the native jars (or the Android AAR) must be the same version: move them all to `2.1.3.5` together.

## Security hardening

libtorrent fixed a batch of issues found in a security review. jlibtorrent 2.1.3.5 includes all of them:

- **SSL torrents:** a memory leak is fixed, and loading their certificates is stricter.
- **SOCKS5 proxies:** libtorrent no longer answers an authentication request the proxy did not ask for.
- **Peers:** the request queue size a peer announces is parsed more strictly, and peer lookups in the peer list are faster.
- **Files on disk:** symlinks in a torrent are checked more strictly, and open files are always closed.
- **DHT:** items are always fully initialized.
- **UDP trackers:** a tracker that timed out could be aborted in the middle of its own timeout handling. Changing the proxy settings could also break UDP trackers. Both are fixed.
- **Web seeds, magnet links and resume data:** the URLs of web seeds and trackers are validated, and stale web seed restart data is cleared.
- **UPnP:** routers that report control URLs with control characters, or that point back at the local machine, are ignored.

## I2P lookups happen when they are needed

An I2P peer is known by a long destination, and turning one into something libtorrent can connect to takes a lookup through the I2P router. Until now libtorrent looked up every I2P peer it learned about. A single peer exchange message full of I2P destinations could queue thousands of lookups at once. Now a peer is looked up only when libtorrent connects to it ([arvidn/libtorrent#9386](https://github.com/arvidn/libtorrent/pull/9386)). I2P peers from trackers work the same way.

## Hybrid torrents no longer fail after a bad piece

A hybrid torrent carries both BitTorrent v1 and v2 hashes. If one piece failed its hash check twice, the torrent could stop with "v1 and v2 hashes do not describe the same data". That's fixed, along with:

- a loop of hash requests with peers that reject them;
- a piece being reported as passed twice;
- resume data with a truncated piece layer failing to load.

## Other fixes

- A data race when a session plugin was added while another thread read alerts.
- Trackers that fail together now trigger one new announce, not one each.
- Smaller fixes in IP filters, peer ports, the piece picker, SSDP and `write_torrent_file`.

The next FrostWire releases for desktop and Android ship with 2.1.3.5. Both already build with it.

## Install

```groovy
repositories {
    maven { url 'https://dl.frostwire.com/maven' }
}
dependencies {
    implementation 'com.frostwire:jlibtorrent:2.1.3.5'
    // plus the native jar(s) for your platforms, or on Android:
    // implementation 'com.frostwire:jlibtorrent-android:2.1.3.5'
}
```

## Docs and links

- API docs: [docs.frostwire.com/jlibtorrent/latest](https://docs.frostwire.com/jlibtorrent/latest/)
- GitHub release: [release/2.1.3.5](https://github.com/frostwire/frostwire-jlibtorrent/releases/tag/release%2F2.1.3.5)
- Full changelog: [changelog.txt](https://github.com/frostwire/frostwire-jlibtorrent/blob/master/changelog.txt)

## Thanks

Thanks to the libtorrent developers for this round of hardening, and to the FrostWire users who run this code every day.
