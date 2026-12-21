frostwire-jlibtorrent
=====================
![JLibtorrent Logo](logo/jlibtorrent_logo_color.png)

A swig Java interface for libtorrent by the makers of FrostWire.

Develop libtorrent based apps with the joy of coding in Java.

[Discord Developer Chatroom Invite](https://discord.com/invite/8nWfSGhNdX)

Documentation
========

- **API reference (javadoc): https://docs.frostwire.com/jlibtorrent/latest/** ([this version](https://docs.frostwire.com/jlibtorrent/2.1.3.5/)). It is rebuilt every day from `master` and published for every version.
- A documentation gate keeps it complete: `./gradlew javadocCoverage` fails when a public class, method, field or constant has no javadoc comment that is not already listed in [`doc-coverage-baseline.txt`](doc-coverage-baseline.txt). The baseline can only shrink: document a declaration, delete its line (`./gradlew javadocCoverage -PdocCoverageUpdate` does it for you). CI runs it on every push and pull request.
- Examples: [`src/test/java/com/frostwire/jlibtorrent/demo`](src/test/java/com/frostwire/jlibtorrent/demo).
- libtorrent's own manual describes what each setting and alert means: https://www.libtorrent.org/reference.html

Quick start
========

Requires Java 17 or later (Android: API 26 or later). Add the dependencies from **Using** below, then:

```java
SessionManager session = new SessionManager();

session.addListener(new AlertListener() {
    @Override
    public int[] types() {
        return null; // null: every alert; or return the AlertType values you want, see AlertType#swig()
    }

    @Override
    public void alert(Alert<?> alert) {
        switch (alert.type()) {
            case ADD_TORRENT:
                ((AddTorrentAlert) alert).handle().resume();
                break;
            case TORRENT_FINISHED:
                System.out.println("Finished: " + ((TorrentFinishedAlert) alert).torrentName());
                break;
            default:
                break;
        }
    }
});

session.start();                                          // starts the libtorrent session and the alert loop
session.download(new TorrentInfo(new File("my.torrent")), // or session.fetchMagnet(uri, 30, tempDir) for a magnet
                 new File("downloads"));
// ... later
session.stop();
```

`SessionManager` is the entry point: it owns the session, runs the alert loop and offers the common operations (`download`, `remove`, `find`, rate limits, DHT items, `saveState`). The classes `SessionHandle` and `TorrentHandle` expose the full libtorrent API for the session and for each torrent, and `SettingsPack` holds every libtorrent setting.

I2P
========

jlibtorrent supports torrents and peers on the [I2P](https://geti2p.net) network through an I2P router's SAM bridge (I2P's own router and i2pd both provide one; 7656 is the usual SAM port). libtorrent does not support I2P torrents until a SAM bridge is configured:

```java
SettingsPack sp = new SettingsPack();
sp.setString(settings_pack.string_types.i2p_hostname.swigValue(), "127.0.0.1"); // the SAM bridge
sp.setInteger(settings_pack.int_types.i2p_port.swigValue(), 7656);
// default false. true lets I2P torrents also get peers from other sources than the tracker and
// connect to regular IP addresses, which gives up the anonymity of I2P for those connections
sp.setBoolean(settings_pack.bool_types.allow_i2p_mixed.swigValue(), false);
session.applySettings(sp);
```

- A torrent is an I2P torrent when one of its trackers has a host name ending in `.i2p`: `TorrentInfo.isI2p()`.
- Problems talking to the SAM bridge are reported with `I2pAlert`; peers refused by the mixed-mode rules with `PeerBlockedAlert` (`I2P_MIXED`).
- An I2P peer has the `i2p_socket` flag in `PeerInfo.flags()` and no IP address: `PeerInfo.ip()` is meaningless for it. Its destination (a SHA-256 hash of it) is on the native `peer_info`, `get_i2p_destination()`; see the notes on `PeerInfo`.
- The I2P tunnel quantity and length (number of hops, 0 to 7) are the `i2p_inbound_quantity`, `i2p_outbound_quantity`, `i2p_inbound_length` and `i2p_outbound_length` integer settings; they take effect the next time the SAM connection is established.

Using
========

## Maven packages

We've finally created a Maven Repository for our [releases](https://github.com/frostwire/frostwire-jlibtorrent/releases)

### Android: one AAR (recommended, 2.0.15.2 and later)

`com.frostwire:jlibtorrent-android` is an Android library (AAR) holding the Java classes, the native library for every ABI (armeabi-v7a, arm64-v8a, x86, x86_64) and its own R8/ProGuard keep rules, so it replaces `jlibtorrent` plus the four `jlibtorrent-android-<arch>` jars, and you don't add keep rules yourself. Pick the ABIs your APK ships with `abiFilters`; Google Play App Bundles deliver only the device's ABI either way.

```groovy
android {
    defaultConfig {
        ndk { abiFilters "arm64-v8a", "x86_64" } // optional: only the ABIs you ship
    }
}

dependencies {
    implementation 'com.frostwire:jlibtorrent-android:2.1.3.5'
}
```

The AAR is built from the jars below, which are still published for projects that prefer them.

### Jars

build.gradle (Groovy) example
```groovy
repositories {
    maven {
        url "https://dl.frostwire.com/maven"
        content {
            includeGroup "com.frostwire"
        }
    }
}

dependencies {
    def jlibtorrent_version = '2.1.3.5' // change version for latest

    // ALL ARCHITECTURES need the java .class wrappers jlibtorrent.jar
    implementation 'com.frostwire:jlibtorrent:' + jlibtorrent_version

    // ANDROID with jars (or use the jlibtorrent-android AAR above instead of these and jlibtorrent)
    implementation 'com.frostwire:jlibtorrent-android-arm:' + jlibtorrent_version
    implementation 'com.frostwire:jlibtorrent-android-arm64:' + jlibtorrent_version
    implementation 'com.frostwire:jlibtorrent-android-x86:' + jlibtorrent_version
    implementation 'com.frostwire:jlibtorrent-android-x86_64:' + jlibtorrent_version

    // WINDOWS x86_64
    implementation 'com.frostwire:jlibtorrent-windows:' + jlibtorrent_version

    // MAC OS x86_64 (Intel)
    implementation 'com.frostwire:jlibtorrent-macosx-x86_64:' + jlibtorrent_version
    // MAC OS arm64 (Apple Silicon)
    implementation 'com.frostwire:jlibtorrent-macosx-arm64:' + jlibtorrent_version

    // LINUX x86_64
    implementation 'com.frostwire:jlibtorrent-linux-x86_64:' + jlibtorrent_version
    // LINUX arm64
    implementation 'com.frostwire:jlibtorrent-linux-arm64:' + jlibtorrent_version
}
```

build.gradle.kts (Kotlin) example
```kotlin
repositories {
    maven {
        setUrl("https://dl.frostwire.com/maven")
        content {
            includeGroup("com.frostwire")
        }
    }
}

dependencies {
    val jlibtorrentVersion = "2.1.3.5" // change version for latest

    // ALL ARCHITECTURES need the java .class wrappers jlibtorrent.jar
    implementation("com.frostwire:jlibtorrent:$jlibtorrentVersion")

    // ANDROID (needs all of them for most projects if you want to maximize compatibility)
    implementation("com.frostwire:jlibtorrent-android-arm:$jlibtorrentVersion")
    implementation("com.frostwire:jlibtorrent-android-arm64:$jlibtorrentVersion")
    implementation("com.frostwire:jlibtorrent-android-x86:$jlibtorrentVersion")
    implementation("com.frostwire:jlibtorrent-android-x86_64:$jlibtorrentVersion")

    // WINDOWS x86_64
    implementation("com.frostwire:jlibtorrent-windows:$jlibtorrentVersion")

    // MAC OS x86_64 (Intel)
    implementation("com.frostwire:jlibtorrent-macosx-x86_64:$jlibtorrentVersion")
    // MAC OS arm64 (Apple Silicon)
    implementation("com.frostwire:jlibtorrent-macosx-arm64:$jlibtorrentVersion")

    // LINUX x86_64
    implementation("com.frostwire:jlibtorrent-linux-x86_64:$jlibtorrentVersion")
    // LINUX arm64
    implementation("com.frostwire:jlibtorrent-linux-arm64:$jlibtorrentVersion")
}
```

build.sbt SBT example
```scala
// Add the custom FrostWire repository
resolvers += "FrostWire Maven" at "https://dl.frostwire.com/maven"

// Define the library version as a variable
val jlibtorrentVersion = "2.1.3.5" // change version for latest

// Add all the necessary library dependencies
libraryDependencies ++= Seq(
  // ALL ARCHITECTURES need the java .class wrappers jlibtorrent.jar
  "com.frostwire" % "jlibtorrent" % jlibtorrentVersion,

  // ANDROID (needs all of them for most projects if you want to maximize compatibility)
  "com.frostwire" % "jlibtorrent-android-arm" % jlibtorrentVersion,
  "com.frostwire" % "jlibtorrent-android-arm64" % jlibtorrentVersion,
  "com.frostwire" % "jlibtorrent-android-x86" % jlibtorrentVersion,
  "com.frostwire" % "jlibtorrent-android-x86_64" % jlibtorrentVersion,

  // WINDOWS x86_64
  "com.frostwire" % "jlibtorrent-windows" % jlibtorrentVersion,

  // MAC OS x86_64 (Intel)
  "com.frostwire" % "jlibtorrent-macosx-x86_64" % jlibtorrentVersion,
  // MAC OS arm64 (Apple Silicon)
  "com.frostwire" % "jlibtorrent-macosx-arm64" % jlibtorrentVersion,

  // LINUX x86_64
  "com.frostwire" % "jlibtorrent-linux-x86_64" % jlibtorrentVersion,
  // LINUX arm64
  "com.frostwire" % "jlibtorrent-linux-arm64" % jlibtorrentVersion
)
```

Maven example
```xml
<project>
    <properties>
        <jlibtorrent.version>2.1.3.5</jlibtorrent.version>
    </properties>

    <repositories>
        <repository>
            <id>frostwire-maven</id>
            <url>https://dl.frostwire.com/maven</url>
        </repository>
    </repositories>

    <dependencies>
        <!-- ALL ARCHITECTURES need the java .class wrappers jlibtorrent.jar -->
        <dependency>
            <groupId>com.frostwire</groupId>
            <artifactId>jlibtorrent</artifactId>
            <version>${jlibtorrent.version}</version>
        </dependency>

        <!-- ANDROID projects need all the following artifacts to maximize chip compatibility -->
        <dependency>
            <groupId>com.frostwire</groupId>
            <artifactId>jlibtorrent-android-arm</artifactId>
            <version>${jlibtorrent.version}</version>
        </dependency>
        <dependency>
            <groupId>com.frostwire</groupId>
            <artifactId>jlibtorrent-android-arm64</artifactId>
            <version>${jlibtorrent.version}</version>
        </dependency>
        <dependency>
            <groupId>com.frostwire</groupId>
            <artifactId>jlibtorrent-android-x86</artifactId>
            <version>${jlibtorrent.version}</version>
        </dependency>
        <dependency>
            <groupId>com.frostwire</groupId>
            <artifactId>jlibtorrent-android-x86_64</artifactId>
            <version>${jlibtorrent.version}</version>
        </dependency>

        <!-- WINDOWS x86_64 -->
        <dependency>
            <groupId>com.frostwire</groupId>
            <artifactId>jlibtorrent-windows</artifactId>
            <version>${jlibtorrent.version}</version>
        </dependency>

        <!-- MAC OS X86_64 (Intel) -->
        <dependency>
            <groupId>com.frostwire</groupId>
            <artifactId>jlibtorrent-macosx-x86_64</artifactId>
            <version>${jlibtorrent.version}</version>
        </dependency>

        <!-- MAC OS ARM64 (Apple Silicon) -->
        <dependency>
            <groupId>com.frostwire</groupId>
            <artifactId>jlibtorrent-macosx-arm64</artifactId>
            <version>${jlibtorrent.version}</version>
        </dependency>

        <!-- LINUX X86_64 -->
        <dependency>
            <groupId>com.frostwire</groupId>
            <artifactId>jlibtorrent-linux-x86_64</artifactId>
            <version>${jlibtorrent.version}</version>
        </dependency>

        <!-- LINUX ARM64 -->
        <dependency>
            <groupId>com.frostwire</groupId>
            <artifactId>jlibtorrent-linux-arm64</artifactId>
            <version>${jlibtorrent.version}</version>
        </dependency>
    </dependencies>
</project>
```

## Manual use of .jar files

[Download the latest release .jars](https://github.com/frostwire/frostwire-jlibtorrent/releases)

All platforms will need you to use at least 2 `.jar` files.

The `.jar` with the java classes -> `jlibtorrent-w.x.y.z.jar` and a secondary `.jar`s containing the JNI binary library for the particular OS and CPU architecture.

In the case of desktop operating systems, you might want to extract the shared library inside the jar (.dll, .so, .dylib) and place it in a folder specified by the `java.library.path`

The secondary jars are:
 - Windows: `jlibtorrent-windows-w.x.y.z.jar` (x86_64 .dll)
 - Mac: `jlibtorrent-macosx-x86_64-w.x.y.z.jar` (x86_64 .dylib), `jlibtorrent-macosx-arm64-w.x.y.z.jar` (arm64 .dylib)
 - Linux: `jlibtorrent-linux-x86_64-w.x.y.z.jar` (x86_64 .so), `jlibtorrent-linux-arm64-w.x.y.z.jar` (arm64 .so)

In the case of Android, either use the AAR, `jlibtorrent-android-w.x.y.z.aar` from the release (Java classes, every ABI's library and its keep rules in one file), or put the following 5 jars in your project's `libs` folder (see [FrostWire for Android's](https://github.com/frostwire/frostwire/tree/master/android/libs) as an example):
 - `jlibtorrent-w.x.y.z.jar`
 - `jlibtorrent-android-arm-w.x.y.z.jar`
 - `jlibtorrent-android-arm64-w.x.y.z.jar`
 - `jlibtorrent-android-x86-w.x.y.z.jar`
 - `jlibtorrent-android-x86_64-w.x.y.z.jar`

If you use ProGuard to obfuscate/minify make sure to add the following statement

`-keep class com.frostwire.jlibtorrent.swig.libtorrent_jni {*;}`


Note that there are multiple version of jlibtorrent for different platforms: `jlibtorrent`, `jlibtorrent-windows`, `jlibtorrent-linux`, `jlibtorrent-macosx` and `jlibtorrent-android-<arch>`. These are all different artifacts.

For examples look at https://github.com/frostwire/frostwire-jlibtorrent/tree/master/src/test/java/com/frostwire/jlibtorrent/demo

I2P: `demo/I2pTorrent.java` shows the SAM bridge settings, the per torrent choice of I2P only, clearnet only or mixed (`PeerNetworks`), and how to tell I2P peers apart.

Architectures supported:

- Android (armeabi-v7a, arm64-v8a, x86, x86_64) sdk 26 (Android 8.0) and up: the native libraries are built for API 26
  - ✅ **Android 16 KB page size compatible** (required for Google Play as of Nov 2025)
- Linux (x86_64, arm64)
- Windows (x86_64)
- Mac OS X (x86_64, arm64)

Building
================================

All Android native libraries are built with 16 KB page size compatibility for Google Play requirements (mandatory as of Nov 2025).

**For detailed build instructions, see [BUILD_MANUAL.md](BUILD_MANUAL.md)**

### Quick Start

**Build macOS binaries** (requires macOS computer):
```bash
cd swig
./prepare-macos.sh   # One-time setup
./build-macos.sh     # Build for current architecture
```

**Build all other platforms** (requires Docker):
```bash
cd swig
./docker_build_binaries.sh   # Builds Windows, Linux, Android
```

### Build Output

The resulting JAR files will be in `./build/libs/`:
 - `jlibtorrent-w.x.y.z.jar` - Java wrapper classes (all platforms)
 - `jlibtorrent-macosx-x86_64-w.x.y.z.jar` - macOS Intel (x86_64)
 - `jlibtorrent-macosx-arm64-w.x.y.z.jar` - macOS Apple Silicon (arm64)
 - `jlibtorrent-windows-w.x.y.z.jar` - Windows x86_64
 - `jlibtorrent-linux-x86_64-w.x.y.z.jar` - Linux x86_64
 - `jlibtorrent-linux-arm64-w.x.y.z.jar` - Linux arm64
 - `jlibtorrent-android-arm-w.x.y.z.jar` - Android armeabi-v7a
 - `jlibtorrent-android-arm64-w.x.y.z.jar` - Android arm64-v8a
 - `jlibtorrent-android-x86-w.x.y.z.jar` - Android x86
 - `jlibtorrent-android-x86_64-w.x.y.z.jar` - Android x86_64

### Native Libraries

Raw native library files (.so, .dylib, .dll) are available in:
```
./swig/bin/release/
├── windows/x86_64/jlibtorrent.dll
├── macosx/x86_64/libjlibtorrent.dylib
├── macosx/arm64/libjlibtorrent.dylib
├── linux/x86_64/libjlibtorrent.so
├── linux/arm64/libjlibtorrent.so
└── android/
    ├── armeabi-v7a/libjlibtorrent.so
    ├── arm64-v8a/libjlibtorrent.so
    ├── x86/libjlibtorrent.so
    └── x86_64/libjlibtorrent.so
```

### Prerequisites

**macOS (native build):**
- Xcode Command Line Tools
- Homebrew with: wget, pcre2, automake, autoconf, bison

**All other platforms (Docker):**
- Docker installed and running
- 8+ GB RAM (16+ GB recommended)
- 20-30 GB free disk space

For detailed prerequisites and troubleshooting, see [BUILD_MANUAL.md](BUILD_MANUAL.md).

Building a release with GitHub Actions
================================

**The short way:** write the release's blog post as `RELEASE-<version>-blog-post.md` (title on the first line as `# ...`), commit it with the version bump, and run

```bash
make release          # the plan and the preflight checks for build.gradle's version; changes nothing
make release GO=1     # build, verify, publish, Maven, blog post, tweet text
make release-status   # which steps are done
```

Every build, test and release step, in CI and on a laptop, goes through the `Makefile` (`make` lists the targets), as in the other FrostWire projects. `make release` runs [`tools/release.py`](tools/release.py), which runs the steps below in order, asks before each public one, and picks up where it stopped when run again (state in `.release/<version>/`). It refuses to start without the blog post and does not report the release done until the post is on blog.frostwire.com. The tweet text it writes is posted by hand. The rest of this section is what it does, step by step.

The **Build release** workflow ([`.github/workflows/build-release.yml`](.github/workflows/build-release.yml)) builds all 12 jars and the Android AAR on GitHub's runners and attaches them to a GitHub release. You don't need the Macs or the EC2 builder. It's free for this public repository.

| Jars | Runner |
|---|---|
| `jlibtorrent`, `-sources`, `-javadoc` | `ubuntu-latest` |
| Linux x86_64 and arm64, Windows x86_64, Android arm/arm64/x86/x86_64 | `ubuntu-latest`, inside the [`swig/Dockerfile`](swig/Dockerfile) image |
| macOS arm64 | `macos-15` (Apple Silicon) |
| macOS x86_64 | `macos-15-intel` (GitHub's last hosted Intel image) |

### 1. Prepare the version on master

1. Set the new version as the fallback in `build.gradle`, for example `?: '2.1.3.5'`. The native libraries embed this version (`run-swig.sh` reads it), and the Java side refuses a native library of another version. That's why the workflow refuses a release tag that doesn't match `build.gradle`.
2. Regenerate the SWIG sources if the bindings or the version changed (`cd swig && ./run-swig.sh`).
3. Add the release notes at the top of `changelog.txt`, dated the release day: `2.1.3.5 (2026-12-20)`.
4. Write the blog post as `RELEASE-<version>-blog-post.md` (see `RELEASE-2.1.3.5-blog-post.md`): what changed for the people who use the library, the upgrade-together warning, install snippet, links.
5. Commit and push to master.

### 2. Run the workflow

Go to **Actions → Build release → Run workflow** on `master` and enter the release tag, e.g. `release/2.1.3.5`. From a terminal:

```bash
gh workflow run build-release.yml --repo frostwire/frostwire-jlibtorrent --ref master -f release_tag=release/2.1.3.5
gh run watch --repo frostwire/frostwire-jlibtorrent   # pick the run to follow it
```

What it does:
- It checks that the tag's version matches `build.gradle`.
- It builds the Docker image once per `swig/Dockerfile` revision and stores it in GHCR (`ghcr.io/frostwire/jlibtorrent-build:<hash of the Dockerfile>`). Later runs pull it. The first run after a Dockerfile change spends roughly an extra hour building OpenSSL for six targets and downloading the NDK.
- It builds the Java jars, the seven Docker targets and the two macOS architectures in parallel. Expect one to two hours. The macOS jobs cache `~/src` (Boost, OpenSSL, libtorrent, SWIG), so their later runs are faster.
- It runs [`.github/scripts/verify_release_jars.py`](.github/scripts/verify_release_jars.py) on the result. The script checks that all 12 jars and the AAR are present. For every native jar it checks that it holds exactly one library, at the path `NativeLibraryLoader` loads from, for the right CPU and with the release version, pinned libtorrent commit, OpenSSL version and linked thread backend (Windows or pthreads). It also checks the Java JNI version. It also checks that 64-bit Android libraries have 16 KB aligned segments, and that the AAR (packed by [`.github/scripts/build_android_aar.py`](.github/scripts/build_android_aar.py)) holds exactly the Java jar and the Android jars' libraries. You can run it locally too: `make verify-release DIST=build/libs` (the directory must include `SHA256SUMS.txt`; `make checksums DIST=build/libs` writes it) verifies every artifact before publication. Only a draft targeting the same commit can have its assets replaced.
- It writes `SHA256SUMS.txt`, saves everything as the run artifact `jlibtorrent-<version>`, and uploads the jars and checksums to the release. If the release doesn't exist yet, it creates it as a **draft** on the commit it built. Rerunning replaces the assets (`--clobber`).

Leave the release tag empty for a trial build: you get the run artifacts and no release is touched.

If one platform fails, its error is in that job's log. The other platforms still finish (`fail-fast: false`), but nothing is uploaded to the release until all of them pass. Fix the problem and run the workflow again.

### 3. Publish

1. Open the draft under [Releases](https://github.com/frostwire/frostwire-jlibtorrent/releases), write the release notes (or paste the blog post) and press **Publish**. Publishing creates the `release/x.y.z.w` tag on the commit the draft targets.
2. Publishing starts **Publish Java Package** (`publish.yml`) automatically: it downloads the 12 jars and the AAR from the release and publishes the 11 `com.frostwire:jlibtorrent*` artifacts to GitHub Packages. Wait for it to finish before step 3. To publish a release's packages again, run it by hand with the release tag:
   ```bash
   gh workflow run publish.yml --repo frostwire/frostwire-jlibtorrent --ref master -f release_tag=release/2.1.3.5
   ```
3. The Maven repository at `https://dl.frostwire.com/maven` is updated by the last job of the same workflow, `deploy-maven`. It connects to virginia1 with the restricted key `VIRGINIA1_DEPLOY_KEY` (it can only run `deploy X.Y.Z.W` or `rollback`; the forced command is `jlibtorrent-maven-deploy-receiver` in frostwire-tools), which runs [`deploy_jlibtorrent_maven_release.sh`](deploy_jlibtorrent_maven_release.sh). The www.frostwire.com/downloads page follows the metadata this writes, so the script cannot half-deploy: it downloads the `.pom` and `.sha1` files of the version from GitHub Packages into a staging directory (any HTTP error stops it), validates them, checks that every binary, the sources jar and the javadoc jar exist as release assets, takes a snapshot of the repository (`~/maven-backups` on virginia1, newest 20 kept), swaps the version directories in with renames and rewrites each `maven-metadata.xml` atomically. A failure before the snapshot changes nothing. The job then requests every `.pom`, `.jar`, the Android `.aar` and `.module` and both `maven-metadata.xml` files from `dl.frostwire.com`; if any is missing it restores the snapshot (`rollback`) and fails. Last it checks that the downloads page links the new jar. A green **Publish Java Package** run therefore means the repository and the website serve the release. To redo only this job, run the workflow again with the release tag (step 2). By hand, on virginia1: `deploy_jlibtorrent_maven_release 2.1.3.5`, and to undo a deploy: `deploy_jlibtorrent_maven_release --rollback`.

### 4. Announce

A release is not done until it is announced. `tools/release.py` posts `RELEASE-<version>-blog-post.md` on blog.frostwire.com (categories jlibtorrent and releases) with a featured image drawn for the release: the version and the rest of the post's title on a card (`make release-card` draws it to look at first), with the WordPress.com token from `$FW_WORDPRESS_TOKEN` or the Keychain item `frostwire-cli-wordpress`, and writes the tweet for @frostwire to `.release/<version>/tweet.txt`. The blog step also makes the GitHub release's notes a link to the post followed by its text. A post published by hand is recorded with `make release GO=1 PHASE=blog BLOG_URL=<url>`; `make release-blog` runs only the blog step.

The local builds in **Building** above (macOS scripts, and Docker on any x86_64 Linux machine) still work and produce the same jars; use them when you need a build GitHub can't run, such as a debug build. The AWS EC2 builder was retired after 2.0.15.1, the first release built entirely by this workflow.

Projects using jLibtorrent
==========================
- [FrostWire](http://www.frostwire.com) (both desktop and android editions)
- [TorrentStream-Android](https://github.com/mianharisali/TorrentStream-Android)
- [Simple-Torrent-Android](https://github.com/masterwok/simple-torrent-android)
- [TorrentTunes-Client](https://github.com/dessalines/torrenttunes-client)
- [LibreTorrent](https://github.com/proninyaroslav/libretorrent)

License
========

This software is offered under the MIT License, available [here](LICENSE.md).
