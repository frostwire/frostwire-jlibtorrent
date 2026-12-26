# Makefile for frostwire-jlibtorrent. `make` lists the commands.
#
# Every build, test, release and CI job goes through these targets, as in the other FrostWire
# projects, so nobody (people, agents, GitHub Actions) has to remember script paths or long
# Gradle lines. The native libraries are built by the swig/build-*.sh scripts that
# build-release.yml runs on each platform.
.PHONY: help jars javadoc-coverage scripts-test gates android-aar checksums verify-release \
	attach-draft maven-dry-run maven release release-status release-blog release-card libtorrent-tidy

default: help

# The version build.gradle falls back to; CI passes VERSION= from the release tag.
VERSION ?= $(shell sed -n "s/^version = .*'\([0-9][0-9.]*\)'.*/\1/p" build.gradle)
GRADLE ?= ./gradlew --no-daemon
PYTHON ?= python3
# Where a release's jars, AAR and SHA256SUMS.txt are gathered.
DIST ?= dist
SHA256SUM ?= sha256sum

help: ## List the commands
	@grep -E '^[a-z-]+:.*## ' $(MAKEFILE_LIST) | awk 'BEGIN {FS = ":.*## "} {printf "  make %-18s %s\n", $$1, $$2}'

# ----------------------------------------------------------------------------------------------------------------------
# Build and gates
# ----------------------------------------------------------------------------------------------------------------------

jars: ## The Java jar, sources jar and javadoc jar in build/libs
	$(GRADLE) jar sourcesJar javadocJar

javadoc-coverage: ## Fail unless every public API element is documented
	$(GRADLE) javadocCoverage

scripts-test: ## Tests of the release tooling (.github/scripts, tools/release.py)
	$(PYTHON) -B -m unittest discover -s .github/scripts

gates: scripts-test javadoc-coverage ## What a commit must pass

# A libtorrent checkout with its submodules, the commit to check and the branch it goes to.
LT ?= libtorrent
REV ?= HEAD
BASE ?= origin/RC_2_1

libtorrent-tidy: ## clang-tidy, clang-format and warnings on a libtorrent branch (LT=, REV=, BASE=) before it goes upstream
	$(PYTHON) -B tools/libtorrent_tidy.py $(LT) --rev $(REV) --base $(BASE)

# ----------------------------------------------------------------------------------------------------------------------
# Release artifacts (build-release.yml and publish.yml run these)
# ----------------------------------------------------------------------------------------------------------------------

android-aar: ## Assemble the Android AAR in DIST from the native Android jars there
	$(PYTHON) -I .github/scripts/build_android_aar.py $(DIST) $(VERSION)

checksums: ## Write DIST/SHA256SUMS.txt for the jars and the AAR
	cd $(DIST) && $(SHA256SUM) -- *.jar *.aar > SHA256SUMS.txt

verify-release: ## Check every jar and the AAR in DIST: architectures, paths, VERSION, 16 KB alignment, checksums
	$(PYTHON) -I .github/scripts/verify_release_jars.py $(DIST) $(VERSION) --checksums

attach-draft: ## Attach DIST to the draft release of VERSION (CI only: needs GH_TOKEN)
	bash .github/scripts/attach_draft.sh

maven-dry-run: ## What `make maven` would publish to GitHub Packages
	$(GRADLE) publish --dry-run

maven: ## Publish to GitHub Packages (CI only: needs USERNAME and TOKEN)
	$(GRADLE) publish

# ----------------------------------------------------------------------------------------------------------------------
# Release (tools/release.py)
# ----------------------------------------------------------------------------------------------------------------------

release: ## Release VERSION: plan and preflight, or `make release GO=1` (build, verify, publish, Maven, blog post, tweet text)
	$(PYTHON) tools/release.py $(VERSION) $(if $(GO),--go) $(if $(PHASE),--phase $(PHASE)) \
		$(if $(BLOG_URL),--blog-url $(BLOG_URL)) $(if $(YES),--yes)

release-status: ## Which release phases are done for VERSION, then the preflight
	$(PYTHON) tools/release.py $(VERSION)

release-blog: ## Post VERSION's RELEASE-<version>-blog-post.md on blog.frostwire.com (asks first)
	$(MAKE) release GO=1 PHASE=blog

release-card: ## Draw VERSION's blog post card (featured image) into .release/VERSION/ to look at it
	$(PYTHON) tools/release.py $(VERSION) --card
