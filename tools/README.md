# tools

## release.py: a release from version bump to blog post

Run it through make: `make release` shows the plan and runs the preflight checks for
build.gradle's version (`VERSION=` for another); `make release GO=1` runs the phases
(preflight, build, verify, publish, blog, tweet, final), asking before each public step and
skipping the ones finished earlier (state in `.release/<version>/`). Preflight refuses a release
without a committed `RELEASE-<version>-blog-post.md`, and `final` refuses to call it done until the
post is on blog.frostwire.com. `make release-blog` runs only the blog step, which also puts the post
on the GitHub release. See "Building a release with GitHub Actions" in the README.

## lt_docs.py: libtorrent's documentation in jlibtorrent's Javadoc

jlibtorrent borrows as much documentation as possible from libtorrent. libtorrent documents
itself with `//` comments in `include/libtorrent/*.hpp` and with the metric descriptions in
`src/session_stats.cpp`. `lt_docs.py` extracts those comments (at the revision pinned in
`LibTorrent.revision()`, not whatever is checked out in `./libtorrent`), maps jlibtorrent's
declarations to the C++ symbols and writes them as Javadoc.

Python 3, no dependencies. Run from the repository root:

| command | what it does |
| --- | --- |
| `tools/lt_docs.py fill` | documents the declarations listed in `doc-coverage-baseline.txt` that map to an upstream symbol, plus the mechanical members (`swig()`, `fromSwig()`, `UNKNOWN`, wrapping constructors) |
| `tools/lt_docs.py sync` | after the libtorrent pin moves: rewrites every block marked `<!-- libtorrent:SYMBOL -->` from the new sources (hand written `@param`/`@return`/`@see` tags of the block are kept) |
| `tools/lt_docs.py check` | exit 1 if a marked block is out of date or sits on a declaration that does not map to its symbol |
| `tools/lt_docs.py unmapped` | undocumented declarations that have no upstream symbol: write those by hand, checking the libtorrent source |
| `tools/lt_docs.py fill-tags` | fills empty `@return` / `@param` tags from the description |
| `tools/lt_docs.py units` | reports numeric getters whose Javadoc names no unit or quantity (`--strict` makes it fail) |
| `tools/lt_docs.py index` | dumps the extracted symbol index as JSON |

`--rev REV` reads another libtorrent revision, `--rev worktree` the checkout as it is.

A Javadoc block that carries the marker comment belongs to the tool: edit upstream (or the
tool), not the block, or remove the marker to take the block over by hand. Blocks without the
marker are never touched. Never document the generated SWIG classes: they are not part of the
published API.

When libtorrent has no comment for something (for example the picker flags), the text is
written by hand after reading the libtorrent source; do not guess.

After documenting, shrink the coverage ratchet: `./gradlew javadocCoverage -PdocCoverageUpdate`.

The libtorrent text is BSD-3-Clause, Copyright (c) Arvid Norberg; the attribution lives in the
`package-info.java` files.
