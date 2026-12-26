#!/usr/bin/env python3
"""
Run libtorrent's clang-tidy, clang-format and compiler warning gates on a branch before it is pushed upstream.

    make libtorrent-tidy LT=~/src/libtorrent                       # HEAD against origin/RC_2_1
    make libtorrent-tidy LT=~/src/libtorrent BASE=origin/master REV=my-branch

libtorrent's CI treats every clang-tidy warning in src/ and in the headers it includes as an error.
This checks every source file that the branch changes or that includes a file it changes, with the
same version (18) and options, and fails on each finding that the base does not have. The compiler and
system headers are those of an Android NDK, which compile libtorrent's Linux code; a finding that the
base has too comes from that difference.

It reads commits, not the working tree: commit first. The checkout is not touched; both revisions
are checked out into a temporary folder, with the submodules of LT.

CI also compiles with nearly every clang warning on and treats them as errors, in Boost's headers too: a
template of theirs that only our code uses fails the build. So the same sources are compiled with the
warning flags of the branch's Jamfile, for 64 and 32 bit.

What it cannot see: code that Android leaves out. So look at the clang-tidy job of the pull request too.
"""

import argparse
import collections
import concurrent.futures
import glob
import os
import re
import shutil
import subprocess
import sys
import tempfile

WARNING = re.compile(r"^([^:\s][^:\n]*):(\d+):\d+: (?:warning|error): (.*)$", re.M)
FINDING = re.compile(r"^(/[^:\n]+):(\d+):\d+: (?:warning|error): (.*)$", re.M)
WARNING_FLAG = re.compile(r"<cxxflags>(-W\S+)")
TARGETS = ("aarch64-linux-android35", "armv7a-linux-androideabi35")
# What Jamfile sets for `b2 clang_tidy webtorrent=on`.
DEFINES = ["TORRENT_USE_I2P=1", "TORRENT_USE_RTC=1", "TORRENT_USE_OPENSSL", "TORRENT_USE_LIBCRYPTO",
           "TORRENT_SSL_PEERS", "TORRENT_BUILDING_LIBRARY", "OPENSSL_NO_SSL2", "OPENSSL_NO_SSL3",
           "BOOST_ALL_NO_LIB", "BOOST_ASIO_ENABLE_CANCELIO", "BOOST_ASIO_NO_DEPRECATED",
           "BOOST_MULTI_INDEX_DISABLE_SERIALIZATION", "BOOST_SYSTEM_NO_DEPRECATED",
           "_FILE_OFFSET_BITS=64", "RTC_STATIC", "RTC_ENABLE_WEBSOCKET=1"]


def git(repo, *args):
    """The output of a git command in `repo`."""
    return subprocess.run(["git", "-C", repo, *args], check=True, capture_output=True, text=True).stdout


def changed_files(repo, base, rev):
    """C++ files under src/, include/ and test/ that differ between `base` and `rev`."""
    names = git(repo, "diff", "--name-only", "--diff-filter=d", base, rev, "--", "src", "include", "test").split()
    return {name for name in names if name.endswith((".cpp", ".hpp", ".h", ".c"))}


def format_diff(repo, base, rev, bin_folder):
    """What clang-format would change in the lines that differ between `base` and `rev`; CI's
    pre-commit job wants nothing. Unlike clang-tidy it looks at tests and simulations too."""
    run = subprocess.run([sys.executable, os.path.join(bin_folder, "git-clang-format"), "--binary",
                          os.path.join(bin_folder, "clang-format"), "--diff", base, rev],
                         cwd=repo, capture_output=True, text=True)
    if run.returncode not in (0, 1) or run.stderr:
        raise SystemExit(f"git-clang-format failed:\n{run.stderr}")
    return run.stdout if "\n+++ " in run.stdout else ""


def found(output, root):
    """The findings in clang-tidy's `output`, as {(file, line, message)}, without those in
    dependencies and system headers. Each source repeats the findings in the headers it includes."""
    seen = set()
    for path, line, message in FINDING.findall(output):
        path = os.path.relpath(os.path.realpath(path), root)
        if not path.startswith("..") and not path.startswith("deps/"):
            seen.add((path, int(line), message))
    return seen


def warning_flags(jamfile):
    """The warnings that the text of libtorrent's Jamfile turns on and off for clang."""
    rule = jamfile.partition("\nrule warnings ")[2].partition("\nrule ")[0]
    flags = WARNING_FLAG.findall(rule.partition("<toolset>gcc")[0])
    if "-Weverything" not in flags:
        raise SystemExit("found no clang warnings in the Jamfile, has its `rule warnings` changed?")
    return flags


def warned(output, root):
    """The compiler warnings in `output`, as {(file, line, message)}, wherever they are. The compiler
    names the source as it was given, relative to `root`."""
    seen = set()
    for path, line, message in WARNING.findall(output):
        real = os.path.realpath(os.path.join(root, path))
        seen.add((os.path.relpath(real, root) if real.startswith(root + os.sep) else path, int(line), message))
    return seen


def count(seen):
    """How often each finding occurs, as {(file, message): count}. Line numbers are left out,
    because a change moves the lines below it."""
    return collections.Counter((path, message) for path, _, message in seen)


def covering(by_source):
    """A few of the sources that together have every finding of {source: findings}, so that the base
    needs checking only there."""
    missing, chosen = set().union(*by_source.values()), []
    while missing:
        best = max(sorted(by_source), key=lambda source: len(by_source[source] & missing))
        chosen.append(best)
        missing -= by_source[best]
    return chosen


def new_findings(before, after):
    """The findings that occur more often in `after` than in `before`."""
    return sorted(key for key, count in after.items() if count > before.get(key, 0))


class Tree:
    """One revision, checked out apart from the user's checkout."""

    def __init__(self, repo, rev, path, tools):
        self.root, self.tools = os.path.realpath(path), tools
        archive = subprocess.Popen(["git", "-C", repo, "archive", rev], stdout=subprocess.PIPE)
        os.makedirs(path)
        subprocess.run(["tar", "-x", "-C", path], stdin=archive.stdout, check=True)
        if archive.wait():
            raise SystemExit(f"cannot read {rev}")
        shutil.rmtree(os.path.join(path, "deps"), ignore_errors=True)
        os.symlink(os.path.join(os.path.realpath(repo), "deps"), os.path.join(path, "deps"))

    def flags(self):
        rtc = "deps/libdatachannel"
        ours = ["include", "include/libtorrent", "deps/try_signal", "deps/asio-gnutls/include",
                f"{rtc}/include", f"{rtc}/deps/json/include", f"{rtc}/deps/plog/include"]
        out = ["-std=c++20", "-Wno-unknown-warning-option", *self.tools.system]
        return out + [f"-D{it}" for it in DEFINES] + [f"-I{self.root}/{it}" for it in ours]

    def sources_using(self, names, pool, folder="src"):
        """Files in `folder` that are among `names` or include one of them."""
        def uses(source):
            run = subprocess.run([self.tools.clang, "-MM", *self.flags(), source],
                                 cwd=self.root, capture_output=True, text=True)
            if run.returncode:
                raise SystemExit(f"{source} does not compile:\n{run.stderr[-3000:]}")
            read = {os.path.relpath(os.path.realpath(os.path.join(self.root, it)), self.root)
                    for it in run.stdout.replace("\\\n", " ").split()[1:]}
            return source if read & names else None
        sources = sorted(os.path.relpath(it, self.root)
                         for it in glob.glob(f"{self.root}/{folder}/**/*.cpp", recursive=True))
        return [it for it in pool.map(uses, sources) if it]

    def tidy(self, sources, pool):
        """clang-tidy's output for each of `sources`."""
        def check(source):
            run = subprocess.run([self.tools.tidy, "-quiet", "-header-filter=.*", source, "--", "-x", "c++",
                                  *self.flags()], cwd=self.root, capture_output=True, text=True)
            if "clang-diagnostic-error" in run.stdout:
                raise SystemExit(f"{source} does not compile:\n{run.stdout[-3000:]}")
            return run.stdout
        return dict(zip(sources, pool.map(check, sources)))


    def warnings(self, sources, pool):
        """The compiler's output for each of `sources`, with libtorrent's warnings on."""
        with open(os.path.join(self.root, "Jamfile"), encoding="utf-8") as jamfile:
            wanted = warning_flags(jamfile.read())
        # warnings in system headers are not shown, and Boost isn't one in CI
        flags = ["-I" if it == "-isystem" else it for it in self.flags()]

        def compile_for(job):
            source, target = job
            run = subprocess.run([self.tools.clang, *flags, "-target", target, *wanted, "-ferror-limit=0",
                                  "-fsyntax-only", source], cwd=self.root, capture_output=True, text=True)
            if run.returncode:
                raise SystemExit(f"{source} does not compile for {target}:\n{run.stderr[-3000:]}")
            return run.stderr
        jobs = [(source, target) for source in sources for target in TARGETS]
        out = dict.fromkeys(sources, "")
        for (source, _), text in zip(jobs, pool.map(compile_for, jobs)):
            out[source] += text
        return out


class Tools:
    """clang-tidy, clang and the system headers of an Android NDK. The NDK comes for macOS and Linux
    with everything of one clang version, and compiles libtorrent's Linux code, as CI does."""

    def __init__(self, ndk, boost, openssl):
        found = glob.glob(os.path.join(ndk, "toolchains/llvm/prebuilt/*/bin/clang-tidy"))
        if not found:
            raise SystemExit(f"no clang-tidy in {ndk}: pass NDK=, version 27 has clang 18 as CI does")
        self.tidy = found[0]
        self.clang = os.path.join(os.path.dirname(self.tidy), "clang++")
        for folder, header in ((boost, "boost/version.hpp"), (openssl, "openssl/ssl.h")):
            if not os.path.exists(os.path.join(folder, header)):
                raise SystemExit(f"{folder} has no {header}: pass BOOST= or OPENSSL=")
        sysroot = os.path.join(os.path.dirname(os.path.dirname(self.tidy)), "sysroot")
        self.system = ["-target", "aarch64-linux-android35", f"--sysroot={sysroot}",
                       "-isystem", boost, "-isystem", openssl]


def newest_ndk():
    """The newest installed NDK 27, whose clang is version 18."""
    sdk = os.environ.get("ANDROID_HOME") or os.path.expanduser("~/Library/Android/sdk")
    return max(glob.glob(os.path.join(sdk, "ndk/27.*")), default=os.path.join(sdk, "ndk/27"))


def main():
    parser = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    parser.add_argument("checkout", help="libtorrent checkout with its submodules")
    parser.add_argument("--base", default="origin/RC_2_1")
    parser.add_argument("--rev", default="HEAD")
    parser.add_argument("--ndk", default=newest_ndk())
    parser.add_argument("--boost", default=os.path.expanduser("~/src/boost_1_92_0"))
    parser.add_argument("--openssl", default="/opt/homebrew/opt/openssl@3/include")
    parser.add_argument("--jobs", type=int, default=max(1, (os.cpu_count() or 2) // 2))
    args = parser.parse_args()

    tools = Tools(args.ndk, args.boost, args.openssl)
    rev = git(args.checkout, "rev-parse", args.rev).strip()
    base = git(args.checkout, "merge-base", args.base, rev).strip()
    misformatted = format_diff(args.checkout, base, rev, os.path.dirname(tools.tidy))
    print(misformatted + "clang-format: run it on the lines above" if misformatted else "clang-format: fine")
    names = changed_files(args.checkout, base, rev)
    if not names:
        print("clang-tidy: no C++ file under src/, include/ or test/ changed")
        return 1 if misformatted else 0
    with tempfile.TemporaryDirectory(prefix="lt-tidy-") as folder, \
            concurrent.futures.ThreadPoolExecutor(args.jobs) as pool:
        ours = Tree(args.checkout, rev, os.path.join(folder, "ours"), tools)
        sources = ours.sources_using(names, pool)
        print(f"{rev[:9]} against {base[:9]}: {len(names)} files changed, checking {len(sources)} sources", flush=True)
        theirs = None
        failed = bool(misformatted)
        # CI runs clang-tidy on src/ only, but compiles the tests too
        tests = ours.sources_using(names, pool, "test")
        for name, sources, run, read in (("clang-tidy", sources, Tree.tidy, found),
                                         ("warnings", sources + tests, Tree.warnings, warned)):
            by_source = {it: read(text, ours.root) for it, text in run(ours, sources, pool).items()}
            after, before = set().union(*by_source.values()), set()
            if after:
                theirs = theirs or Tree(args.checkout, base, os.path.join(folder, "base"), tools)
                old = [it for it in covering(by_source) if os.path.exists(os.path.join(theirs.root, it))]
                before = set().union(*(read(text, theirs.root) for text in run(theirs, old, pool).values()))
            new = new_findings(count(before), count(after))
            lines = {(path, message): line for path, line, message in sorted(after, reverse=True)}
            for path, message in new:
                print(f"{path}:{lines[path, message]}: {message}")
            print(f"{name}: {len(new)} new findings, {len(after) - len(new)} others", flush=True)
            failed = failed or bool(new)
    return 1 if failed else 0


if __name__ == "__main__":
    sys.exit(main())
