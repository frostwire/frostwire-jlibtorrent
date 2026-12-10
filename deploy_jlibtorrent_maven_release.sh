#!/bin/bash

# FULL RELEASE PROCESS (see the README, "Building a release with GitHub Actions")
# 1. Run the "Build release" workflow (build-release.yml) with release_tag release/2.x.y.z: it builds
#    the 12 jars and the Android AAR and attaches them to a draft release.
# 2. Publish the draft release.
# 3. The "Publish Java Package" workflow (publish.yml) starts by itself: it publishes the packages to GitHub
#    Packages and its last job (deploy-maven) runs this script on virginia1, through the restricted key and the
#    receiver jlibtorrent-maven-deploy-receiver (frostwire-tools), then checks that dl.frostwire.com serves
#    everything. By hand (a login shell on virginia1, it reads GITHUB_PAT from ~/.bash_profile):
#    $ deploy_jlibtorrent_maven_release 2.0.15.2
#    $ deploy_jlibtorrent_maven_release --rollback            # put back the snapshot taken before the last deploy
#    $ deploy_jlibtorrent_maven_release --rollback FILE.tgz   # put back a specific snapshot
#
# www.frostwire.com/downloads follows the version this script deploys: includes/config.php reads the
# <release> of com/frostwire/jlibtorrent/maven-metadata.xml, written below. A bad deploy therefore changes the
# website too, which is why this script is built so that a failure leaves the live repository untouched:
#
#   1. everything is downloaded into a staging directory, never into the live tree, and curl fails on any HTTP
#      error (a GitHub "does not exist" answer must never be stored as a .pom: it happened for 2.0.12.15);
#   2. the staged files are validated: every .pom is a real <project> for that artifact and version, the .sha1
#      files are 40 hex digits, and every file the website and Gradle will request is served (the binaries are
#      redirected to the GitHub release assets, so they are checked there, the sources and javadoc jars too);
#   3. a snapshot of the live tree is taken (tar, a few MB, the newest 20 are kept) before anything is changed;
#   4. each version directory is swapped in with a rename, and each maven-metadata.xml is written to a temporary
#      file and renamed over the old one, so a reader never sees a half-written file;
#   5. versions whose .pom is not a real <project> are left out of the metadata (they are not releases).
#
# Binary .jar and .aar artifacts are served directly from GitHub release assets via a
# 302 redirect configured in nginx (frostwire-tools configs/nginx/virginia1/sites/60-dl.conf,
# dl.frostwire.com). This script therefore only fetches the
# Maven metadata (.pom/.sha1) that GitHub releases do not carry, and regenerates
# the maven-metadata.xml index for each artifact.
#
# Environment (for tests): MAVEN_ROOT (default ~/dl.frostwire.com/maven), BACKUP_DIR (default ~/maven-backups),
# SKIP_ASSET_CHECK=1 (do not request the GitHub release assets), GITHUB_PAT.

set -uo pipefail

USERNAME="gubatron"
PAT="${GITHUB_PAT:-}"
REPO="frostwire/frostwire-jlibtorrent"
MAVEN_ROOT="${MAVEN_ROOT:-$HOME/dl.frostwire.com/maven}"
BACKUP_DIR="${BACKUP_DIR:-$HOME/maven-backups}"
KEEP_BACKUPS=20
ARTIFACTS=(
    "jlibtorrent"
    "jlibtorrent-macosx-arm64"
    "jlibtorrent-macosx-x86_64"
    "jlibtorrent-windows"
    "jlibtorrent-linux-x86_64"
    "jlibtorrent-linux-arm64"
    "jlibtorrent-android-arm"
    "jlibtorrent-android-x86"
    "jlibtorrent-android-arm64"
    "jlibtorrent-android-x86_64"
    "jlibtorrent-android"
)

die() { echo "deploy_jlibtorrent_maven_release: ERROR: $*" >&2; exit 1; }

# The binary's extension: the Android library is an AAR (since 2.0.15.2), everything else a jar.
binary_extension() {
    if [ "$1" = "jlibtorrent-android" ]; then echo "aar"; else echo "jar"; fi
}

# Is $1 a real Maven pom for artifact $2 version $3?
valid_pom() {
    [ -s "$1" ] && grep -q "<project" "$1" \
        && grep -q "<artifactId>$2</artifactId>" "$1" \
        && grep -q "<version>$3</version>" "$1"
}

valid_sha1() { [ -s "$1" ] && [[ "$(tr -d ' \n\r' < "$1" | head -c 64)" =~ ^[0-9a-fA-F]{40}$ ]]; }

# Write maven-metadata.xml (and its .sha1) of one artifact into place with a rename. Only versions whose .pom is a
# real pom are listed.
write_metadata() {
    local artifact="$1" dir="$MAVEN_ROOT/com/frostwire/$1" versions="" v
    for v in $(find "$dir" -maxdepth 1 -type d -name '[0-9]*' -exec basename {} \; | sort -V); do
        if valid_pom "$dir/$v/$artifact-$v.pom" "$artifact" "$v"; then versions="$versions $v"; fi
    done
    [ -n "$versions" ] || { echo "No valid versions for $artifact, skipping metadata generation"; return 0; }
    local latest tmp
    latest=$(printf '%s\n' $versions | sort -V | tail -n 1)
    tmp="$dir/.maven-metadata.xml.new"
    {
        echo '<?xml version="1.0" encoding="UTF-8"?>'
        echo '<metadata>'
        echo '    <groupId>com.frostwire</groupId>'
        echo "    <artifactId>$artifact</artifactId>"
        echo '    <versioning>'
        echo "        <release>$latest</release>"
        echo '        <versions>'
        for v in $versions; do echo "            <version>$v</version>"; done
        echo '        </versions>'
        echo "        <lastUpdated>$LAST_UPDATED</lastUpdated>"
        echo '    </versioning>'
        echo '</metadata>'
    } > "$tmp" || die "cannot write $tmp"
    sha1sum "$tmp" | awk '{print $1}' > "$dir/.maven-metadata.xml.sha1.new"
    mv -f "$dir/.maven-metadata.xml.sha1.new" "$dir/maven-metadata.xml.sha1"
    mv -f "$tmp" "$dir/maven-metadata.xml"
    echo "Generated $dir/maven-metadata.xml with latest version $latest"
}

rollback() {
    local snap="${1:-}"
    [ -n "$snap" ] || snap=$(ls -1t "$BACKUP_DIR"/maven-*.tgz 2>/dev/null | head -n 1)
    [ -n "$snap" ] && [ -f "$snap" ] || die "no snapshot to roll back to (looked in $BACKUP_DIR)"
    tar tzf "$snap" >/dev/null 2>&1 || die "snapshot $snap is not a readable tar.gz"
    local work; work=$(mktemp -d "$MAVEN_ROOT/.rollback.XXXXXX") || die "cannot create a work dir in $MAVEN_ROOT"
    tar xzf "$snap" -C "$work" || { rm -rf "$work"; die "cannot extract $snap"; }
    [ -d "$work/com/frostwire" ] || { rm -rf "$work"; die "snapshot $snap has no com/frostwire"; }
    # keep what is live now, so a rollback can itself be undone
    local now; now=$(date -u +%Y%m%dT%H%M%SZ)
    mkdir -p "$BACKUP_DIR"
    tar czf "$BACKUP_DIR/maven-$now-before-rollback.tgz" -C "$MAVEN_ROOT" com || { rm -rf "$work"; die "cannot snapshot the live tree"; }
    mv "$MAVEN_ROOT/com" "$MAVEN_ROOT/.com.replaced.$now" && mv "$work/com" "$MAVEN_ROOT/com" \
        || die "swap failed; the previous tree is $MAVEN_ROOT/.com.replaced.$now"
    rm -rf "$work" "$MAVEN_ROOT/.com.replaced.$now"
    echo "deploy_jlibtorrent_maven_release: rolled back to $snap (the tree it replaced: $BACKUP_DIR/maven-$now-before-rollback.tgz)"
    echo "deploy_jlibtorrent_maven_release: now serving jlibtorrent $(sed -n 's:.*<release>\(.*\)</release>.*:\1:p' "$MAVEN_ROOT/com/frostwire/jlibtorrent/maven-metadata.xml")"
}

[ -d "$MAVEN_ROOT" ] || die "$MAVEN_ROOT does not exist"

if [ "${1:-}" = "--rollback" ]; then
    rollback "${2:-}"
    exit 0
fi

if [ -z "${1:-}" ]; then
    die "VERSION parameter is required (e.g., deploy_jlibtorrent_maven_release 2.0.12.0), or --rollback [SNAPSHOT]"
fi
VERSION="$1"
[[ "$VERSION" =~ ^[0-9]+\.[0-9]+\.[0-9]+\.[0-9]+$ ]] || die "bad version '$VERSION' (expected w.x.y.z)"
[ -n "$PAT" ] || die "GITHUB_PAT is not set"

STAGE=$(mktemp -d "${TMPDIR:-/tmp}/jlibtorrent-maven-stage.XXXXXX") || die "cannot create a staging directory"
trap 'rm -rf "$STAGE"' EXIT

# 1. Download the metadata of the new version into the staging directory. --fail: an HTTP error is an error.
for ARTIFACT in "${ARTIFACTS[@]}"; do
    EXT=$(binary_extension "$ARTIFACT")
    D="$STAGE/$ARTIFACT/$VERSION"
    mkdir -p "$D"
    for F in "$ARTIFACT-$VERSION.pom" "$ARTIFACT-$VERSION.pom.sha1" "$ARTIFACT-$VERSION.$EXT.sha1"; do
        curl --fail --silent --show-error -L --retry 3 -u "$USERNAME:$PAT" -o "$D/$F" \
             "https://maven.pkg.github.com/$REPO/com/frostwire/$ARTIFACT/$VERSION/$F" \
            || die "cannot download $F from GitHub Packages (is $VERSION published by publish.yml, and is GITHUB_PAT valid?); nothing was changed"
    done
done

# 2. Validate what was downloaded.
for ARTIFACT in "${ARTIFACTS[@]}"; do
    EXT=$(binary_extension "$ARTIFACT")
    D="$STAGE/$ARTIFACT/$VERSION"
    valid_pom "$D/$ARTIFACT-$VERSION.pom" "$ARTIFACT" "$VERSION" \
        || die "$ARTIFACT-$VERSION.pom is not a valid pom for $ARTIFACT $VERSION ($(head -c 120 "$D/$ARTIFACT-$VERSION.pom" | tr '\n' ' ')); nothing was changed"
    valid_sha1 "$D/$ARTIFACT-$VERSION.pom.sha1" || die "$ARTIFACT-$VERSION.pom.sha1 is not a SHA-1; nothing was changed"
    valid_sha1 "$D/$ARTIFACT-$VERSION.$EXT.sha1" || die "$ARTIFACT-$VERSION.$EXT.sha1 is not a SHA-1; nothing was changed"
done

# every file the release must serve exists on GitHub (nginx redirects the binaries there); also the two jars the
# website's /downloads links
if [ "${SKIP_ASSET_CHECK:-0}" != "1" ]; then
    FILES=("jlibtorrent-$VERSION-sources.jar" "jlibtorrent-$VERSION-javadoc.jar")
    for ARTIFACT in "${ARTIFACTS[@]}"; do FILES+=("$ARTIFACT-$VERSION.$(binary_extension "$ARTIFACT")"); done
    for F in "${FILES[@]}"; do
        code=$(curl -sIL -o /dev/null -w '%{http_code}' --retry 3 "https://github.com/$REPO/releases/download/release%2F$VERSION/$F")
        [ "$code" = "200" ] || die "release asset $F answers HTTP $code; the release is incomplete; nothing was changed"
    done
fi

# 3. Snapshot the live tree.
mkdir -p "$BACKUP_DIR" || die "cannot create $BACKUP_DIR"
TS=$(date -u +%Y%m%dT%H%M%SZ)
SNAP="$BACKUP_DIR/maven-$TS-before-$VERSION.tgz"
tar czf "$SNAP" -C "$MAVEN_ROOT" com || die "cannot snapshot the live tree; nothing was changed"
tar tzf "$SNAP" >/dev/null 2>&1 || die "the snapshot $SNAP is unreadable; nothing was changed"
echo "deploy_jlibtorrent_maven_release: snapshot $SNAP ($(du -h "$SNAP" | cut -f1)); undo with: deploy_jlibtorrent_maven_release --rollback"
ls -1t "$BACKUP_DIR"/maven-*.tgz 2>/dev/null | tail -n +$((KEEP_BACKUPS + 1)) | while read -r old; do rm -f "$old"; done

# 4. Swap the version directories in (a rename each), then rewrite the metadata (a rename each).
for ARTIFACT in "${ARTIFACTS[@]}"; do
    LIVE_DIR="$MAVEN_ROOT/com/frostwire/$ARTIFACT"
    mkdir -p "$LIVE_DIR"
    NEW="$LIVE_DIR/.$VERSION.new"
    rm -rf "$NEW"
    mv "$STAGE/$ARTIFACT/$VERSION" "$NEW" || die "cannot move $ARTIFACT $VERSION into place (restore with --rollback)"
    if [ -d "$LIVE_DIR/$VERSION" ]; then
        mv "$LIVE_DIR/$VERSION" "$LIVE_DIR/.$VERSION.old" || die "cannot replace $ARTIFACT $VERSION (restore with --rollback)"
    fi
    mv "$NEW" "$LIVE_DIR/$VERSION" || die "cannot publish $ARTIFACT $VERSION (restore with --rollback)"
    rm -rf "$LIVE_DIR/.$VERSION.old"
done

LAST_UPDATED=$(date -u +%Y%m%d%H%M%SZ)
for ARTIFACT in "${ARTIFACTS[@]}"; do
    write_metadata "$ARTIFACT"
done

echo "deploy_jlibtorrent_maven_release: deployed $VERSION; www.frostwire.com/downloads now links jlibtorrent $(sed -n 's:.*<release>\(.*\)</release>.*:\1:p' "$MAVEN_ROOT/com/frostwire/jlibtorrent/maven-metadata.xml")"
