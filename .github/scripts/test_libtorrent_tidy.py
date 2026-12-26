#!/usr/bin/env python3
"""Tests of tools/libtorrent_tidy.py that need no compiler."""

import os
import subprocess
import sys
import tempfile
import unittest

sys.path.insert(0, os.path.join(os.path.dirname(__file__), "../../tools"))
import libtorrent_tidy as tidy  # noqa: E402

READ = "function 'read' has a definition with different parameter names [some-check]"
OUTPUT = f"""/r/include/libtorrent/a.hpp:47:36: warning: {READ}
/r/include/libtorrent/a.hpp:50:1: note: the definition seen here
/r/include/libtorrent/a.hpp:47:36: warning: {READ}
/r/src/a.cpp:167:3: error: redundant call to 'c_str' [other-check]
/r/deps/json/json.hpp:1:1: warning: not ours [some-check]
/usr/include/stdio.h:1:1: warning: not ours [some-check]
"""


class FindingsTest(unittest.TestCase):
    def count(self, output):
        return tidy.count(tidy.found(output, "/r"))

    def test_a_header_finding_repeated_by_each_source_counts_once(self):
        self.assertEqual(tidy.found(OUTPUT, "/r"), {
            ("include/libtorrent/a.hpp", 47, READ),
            ("src/a.cpp", 167, "redundant call to 'c_str' [other-check]")})

    def test_a_finding_that_moved_is_not_new(self):
        self.assertEqual(tidy.new_findings(self.count(OUTPUT), self.count(OUTPUT.replace(":47:", ":90:"))), [])

    def test_a_second_one_of_the_same_kind_is_new(self):
        after = self.count(OUTPUT + OUTPUT.replace(":47:", ":90:"))
        self.assertEqual(tidy.new_findings(self.count(OUTPUT), after), [("include/libtorrent/a.hpp", READ)])

    def test_the_base_is_checked_only_where_it_can_matter(self):
        by_source = {"a": {1, 2}, "b": {2}, "c": {1, 2, 3}, "d": {4}, "e": set()}
        self.assertEqual(tidy.covering(by_source), ["c", "d"])
        self.assertEqual(tidy.covering({"e": set()}), [])


class WarningsTest(unittest.TestCase):
    def test_a_warning_in_a_boost_header_counts(self):
        """#9483 failed CI for including one, with nothing wrong on its own lines."""
        output = "/boost/asio/read_until.hpp:47:51: warning: use of old-style cast [-Wold-style-cast]\n" + OUTPUT
        self.assertIn(("/boost/asio/read_until.hpp", 47, "use of old-style cast [-Wold-style-cast]"),
                      tidy.warned(output, "/r"))
        self.assertIn(("include/libtorrent/a.hpp", 47, READ), tidy.warned(output, "/r"))

    def test_a_warning_in_the_source_itself_counts(self):
        """The compiler gives the source's path relative to the checkout."""
        output = "src/a.cpp:291:47: warning: loses precision [-Wshorten-64-to-32]\n  291 | a: 1:2: warning: b\n"
        self.assertEqual(tidy.warned(output, "/r"), {("src/a.cpp", 291, "loses precision [-Wshorten-64-to-32]")})

    def test_the_flags_are_those_for_clang(self):
        jamfile = """
rule linking ( properties * )
{
	result += <cxxflags>-Wno-linking ;
}

rule warnings ( properties * )
{
	if <toolset>clang in $(properties)
	{
		result += <cxxflags>-Weverything ;
		result += <cxxflags>-Wno-c++98-compat-pedantic ;
	}
	if <toolset>gcc in $(properties)
	{
		result += <cxxflags>-Wvla ;
	}
}
"""
        self.assertEqual(tidy.warning_flags(jamfile), ["-Weverything", "-Wno-c++98-compat-pedantic"])
        self.assertRaises(SystemExit, tidy.warning_flags, "rule other ( )")


class ChangedFilesTest(unittest.TestCase):
    def test_only_sources_and_headers_that_still_exist(self):
        with tempfile.TemporaryDirectory() as repo:
            def git(*args):
                subprocess.run(["git", "-C", repo, "-c", "user.name=t", "-c", "user.email=t@example.com",
                                "-c", "commit.gpgsign=false", *args], check=True, capture_output=True)

            def write(name, text):
                os.makedirs(os.path.join(repo, os.path.dirname(name)), exist_ok=True)
                with open(os.path.join(repo, name), "w") as out:
                    out.write(text)
            git("init", "-q")
            for name in ("src/same.cpp", "src/gone.cpp", "include/a.hpp"):
                write(name, "1")
            git("add", ".")
            git("commit", "-qm", "base")
            git("tag", "base")
            git("rm", "-q", "src/gone.cpp")
            for name in ("include/a.hpp", "src/new.cpp", "test/test_a.cpp", "src/notes.txt"):
                write(name, "2")
            git("add", ".")
            git("commit", "-qm", "change")
            self.assertEqual(tidy.changed_files(repo, "base", "HEAD"), {"include/a.hpp", "src/new.cpp", "test/test_a.cpp"})


if __name__ == "__main__":
    unittest.main()
