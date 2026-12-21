"""Offline tests of tools/release.py. Run python3 -B -m unittest discover -s .github/scripts."""
import datetime
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path
from unittest import mock

sys.path.insert(0, str(Path(__file__).resolve().parents[2] / "tools"))
import release  # noqa: E402

POST = """# jlibtorrent 2.1.3.6: a headline

First paragraph.

Second paragraph.

## What's new

- a change
"""


class ChecksTest(unittest.TestCase):
    def test_version(self):
        self.assertIsNone(release.check_version("2.1.3.6"))
        self.assertIsNotNone(release.check_version("2.1.3"))
        self.assertIsNotNone(release.check_version("release/2.1.3.6"))

    def test_gradle_version(self):
        self.assertEqual("2.1.3.6", release.gradle_version(
            "group = 'com.frostwire'\nversion = project.findProperty('v') ?: '2.1.3.6'\n"))
        self.assertIsNone(release.gradle_version("group = 'x'\n"))

    def test_changelog_must_be_dated_and_this_version(self):
        today = datetime.date(2026, 12, 21)
        self.assertIsNone(release.check_changelog("2.1.3.6 (2026-12-21)\n * x\n", "2.1.3.6", today))
        self.assertIn("expected", release.check_changelog("2.1.3.6 (unreleased)\n", "2.1.3.6", today))
        self.assertIn("not 2.1.3.6", release.check_changelog("2.1.3.5 (2026-12-20)\n", "2.1.3.6", today))
        self.assertIn("future", release.check_changelog("2.1.3.6 (2026-12-22)\n", "2.1.3.6", today))

    def test_post_needs_a_titled_finished_text(self):
        self.assertEqual("jlibtorrent 2.1.3.6: a headline", release.parse_post(POST, "2.1.3.6")[0])
        for bad in ("no title\n\na\n\nb\n\nc", POST.replace("2.1.3.6", "2.1.3.5"),
                    "# jlibtorrent 2.1.3.6\n\nonly one paragraph", POST + "\nTODO: thanks\n"):
            with self.subTest(post=bad[:30]), self.assertRaises(release.ReleaseError):
                release.parse_post(bad, "2.1.3.6")

    def test_tweet_names_the_version_once(self):
        for title, start in (("jlibtorrent 2.1.3.6: faster", "jlibtorrent 2.1.3.6 is out: faster."),
                             ("jlibtorrent 2.1.3.6 fixes a crash", "jlibtorrent 2.1.3.6 fixes a crash."),
                             ("A crash fixed", "jlibtorrent 2.1.3.6 is out: A crash fixed.")):
            with self.subTest(title=title):
                text = release.tweet_text("2.1.3.6", title, "https://blog.frostwire.com/x")
                self.assertTrue(text.startswith(start), text)
                self.assertEqual(1, text.count("jlibtorrent 2.1.3.6"))

    def test_post_urls_are_https(self):
        self.assertEqual("https://blog.frostwire.com/a/", release.https("http://blog.frostwire.com/a/"))
        self.assertEqual("https://blog.frostwire.com/a/", release.https("https://blog.frostwire.com/a/"))

    def test_slug(self):
        self.assertEqual("jlibtorrent-2-1-3-6", release.slug("2.1.3.6"))

    def test_tweet_fits(self):
        url = "https://blog.frostwire.com/2026/12/21/" + "x" * 200
        for title in ("jlibtorrent 2.1.3.6: short", "jlibtorrent 2.1.3.6: " + "long words " * 40):
            with self.subTest(title=title[:40]):
                text = release.tweet_text("2.1.3.6", title, url)
                self.assertLessEqual(release.tweet_length(text), release.TWEET_LIMIT)
                self.assertIn(url, text)
                self.assertIn("com.frostwire:jlibtorrent:2.1.3.6", text)


class GitRepo:
    """A throwaway repository shaped like jlibtorrent's for preflight."""

    def __init__(self, path, version="2.1.3.6", post=POST, commit_post=True):
        self.path = path
        (path / "build.gradle").write_text(f"version = findProperty('v') ?: '{version}'\n")
        (path / "changelog.txt").write_text(f"{version} (2026-12-21)\n * x\n")
        if post is not None:
            (path / f"RELEASE-{version}-blog-post.md").write_text(post)
        git = lambda *a: subprocess.run(["git", *a], cwd=path, check=True, capture_output=True)  # noqa: E731
        git("init", "-q")
        git("add", "build.gradle", "changelog.txt")
        if post is not None and commit_post:
            git("add", f"RELEASE-{version}-blog-post.md")
        git("-c", "user.name=t", "-c", "user.email=t@t", "commit", "-q", "-m", "x")


class PreflightTest(unittest.TestCase):
    def preflight(self, **repo):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            GitRepo(root, **repo)
            r = release.Release("2.1.3.6", root=root, blog_url="https://blog.frostwire.com/x")
            real_run = release.run

            def fake_run(*args, cwd=release.ROOT):
                if args[:2] in (("git", "fetch"), ("gh", "auth")):
                    return ""
                if args[:3] == ("git", "rev-parse", "origin/master"):
                    return real_run("git", "rev-parse", "HEAD", cwd=cwd)
                return real_run(*args, cwd=cwd)

            with mock.patch.object(release, "run", fake_run), \
                    mock.patch.object(release, "check_changelog", return_value=None):
                r.preflight()

    def test_a_release_with_its_post_passes(self):
        self.preflight()

    def test_a_release_without_a_post_is_refused(self):
        with self.assertRaises(release.ReleaseError) as raised:
            self.preflight(post=None)
        self.assertIn("RELEASE-2.1.3.6-blog-post.md", str(raised.exception))

    def test_an_uncommitted_post_is_refused(self):
        with self.assertRaises(release.ReleaseError) as raised:
            self.preflight(commit_post=False)
        self.assertIn("Commit", str(raised.exception))


class FinalTest(unittest.TestCase):
    def test_final_refuses_without_the_blog_url(self):
        with tempfile.TemporaryDirectory() as tmp:
            r = release.Release("2.1.3.6", root=Path(tmp))
            with self.assertRaises(release.ReleaseError) as raised:
                r.final()
            self.assertIn("blog", str(raised.exception))
            r.state.mkdir(parents=True)
            (r.state / "blog-url.txt").write_text("https://blog.frostwire.com/x\n")
            r.final()

    def test_every_phase_runs_until_final(self):
        with tempfile.TemporaryDirectory() as tmp:
            r = release.Release("2.1.3.6", root=Path(tmp))
            ran = []
            for phase in release.PHASES:
                setattr(r, phase, lambda phase=phase: ran.append(phase))
            r.execute()
            self.assertEqual(list(release.PHASES), ran)
            ran.clear()
            r.execute()
            self.assertEqual(["preflight", "final"], ran, "finished phases are skipped on a rerun")


    def test_a_phase_run_alone_on_a_fresh_checkout_has_its_state_folder(self):
        # 2.1.3.5 was released before this script; its blog phase was the first to run.
        with tempfile.TemporaryDirectory() as tmp:
            r = release.Release("2.1.3.6", root=Path(tmp), blog_url="https://blog.frostwire.com/x")
            with mock.patch.object(release, "fetch", return_value=""):
                r.execute("blog")
            self.assertEqual("https://blog.frostwire.com/x\n", (r.state / "blog-url.txt").read_text())
            self.assertTrue(r.done("blog"))


if __name__ == "__main__":
    unittest.main()
