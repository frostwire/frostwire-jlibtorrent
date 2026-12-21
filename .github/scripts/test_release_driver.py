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
            (Path(tmp) / "RELEASE-2.1.3.6-blog-post.md").write_text(
                "# jlibtorrent 2.1.3.6 is out\n\nOne.\n\nTwo.\n\nThree.\n")
            with mock.patch.object(release, "page_loads"), \
                    mock.patch.object(release, "run", return_value="https://blog.frostwire.com/x"):
                r.execute("blog")
            self.assertEqual("https://blog.frostwire.com/x\n", (r.state / "blog-url.txt").read_text())
            self.assertTrue(r.done("blog"))


class PageTest(unittest.TestCase):
    def test_a_blog_page_is_checked_with_curl(self):
        # WordPress.com answers 403 to Python's own HTTP client, whatever its headers, and 200 to
        # curl: the 2.1.3.5 post was up while the script said it did not load.
        with mock.patch.object(release, "run", return_value="") as run:
            release.page_loads("https://blog.frostwire.com/x")
        self.assertEqual("curl", run.call_args.args[0])
        self.assertIn("https://blog.frostwire.com/x", run.call_args.args)
        self.assertIn("--fail", run.call_args.args)

    def test_a_page_that_does_not_load_stops_the_release(self):
        error = subprocess.CalledProcessError(22, ["curl"], stderr="The requested URL returned error: 404")
        with mock.patch.object(release, "run", side_effect=error):
            with self.assertRaises(release.ReleaseError) as raised:
                release.page_loads("https://blog.frostwire.com/x")
        self.assertIn("404", str(raised.exception))


class ReleaseNotesTest(unittest.TestCase):
    def test_the_notes_lead_with_the_post_and_carry_its_text(self):
        notes = release.release_notes("jlibtorrent 2.1.3.6 is out", "First.\n\nSecond.", "https://blog.frostwire.com/x/")
        self.assertTrue(notes.startswith("**Blog post:** [jlibtorrent 2.1.3.6 is out](https://blog.frostwire.com/x/)"))
        self.assertTrue(notes.endswith("First.\n\nSecond.\n"))

    def test_the_blog_phase_puts_the_post_on_the_github_release(self):
        # 2.1.3.5's release said "Release notes to come" after its post was up.
        with tempfile.TemporaryDirectory() as tmp:
            r = release.Release("2.1.3.6", root=Path(tmp), blog_url="https://blog.frostwire.com/x/")
            (Path(tmp) / "RELEASE-2.1.3.6-blog-post.md").write_text(
                "# jlibtorrent 2.1.3.6 is out\n\nOne.\n\nTwo.\n\nThree.\n")
            calls = []

            def run(*args, **_):
                calls.append(args)
                return "Release notes to come" if args[:3] == ("gh", "release", "view") else ""

            with mock.patch.object(release, "page_loads"), mock.patch.object(release, "run", side_effect=run):
                r.execute("blog")
            edit = [c for c in calls if c[:3] == ("gh", "release", "edit")]
            self.assertEqual(1, len(edit), calls)
            notes = Path(edit[0][edit[0].index("--notes-file") + 1]).read_text()
            self.assertIn("https://blog.frostwire.com/x/", notes)
            self.assertIn("Three.", notes)
            # Notes that already link the post are left alone.
            calls.clear()
            with mock.patch.object(release, "page_loads"), \
                    mock.patch.object(release, "run", return_value="see https://blog.frostwire.com/x/") as again:
                r.execute("blog")
                self.assertFalse([c for c in again.call_args_list if c.args[:3] == ("gh", "release", "edit")])


class FeaturedImageTest(unittest.TestCase):
    TITLE = "jlibtorrent 2.1.3.6 brings libtorrent's fixes & repairs hybrid torrents for everyone who seeds"

    def test_the_card_shows_this_version_and_the_rest_of_the_title(self):
        # The 2.1.3.5 post went out with the 2.1.3.3 card: one image for every release.
        svg = release.card_svg("2.1.3.6", self.TITLE)
        self.assertIn(">2.1.3.6<", svg)
        self.assertNotIn("2.1.3.3", svg)
        self.assertIn("libtorrent&#x27;s fixes &amp; repairs", svg)
        self.assertEqual(svg, release.card_svg("2.1.3.6", self.TITLE), "the same release draws the same card")

    def test_the_subtitle_wraps_into_two_lines_at_most(self):
        lines = release.card_lines(self.TITLE, "2.1.3.6")
        self.assertTrue(lines[0].startswith("Brings libtorrent's"))
        self.assertLessEqual(len(lines), 2)
        self.assertTrue(all(len(line) <= release.CARD_LINE for line in lines))

    def post(self, featured):
        return {"ID": 77, "URL": "https://blog.frostwire.com/2026/12/30/jlibtorrent-2-1-3-6/", "status": "publish",
                "featured_image": featured}

    def blog(self, featured):
        with tempfile.TemporaryDirectory() as tmp:
            r = release.Release("2.1.3.6", root=Path(tmp))
            (Path(tmp) / "RELEASE-2.1.3.6-blog-post.md").write_text(f"# {self.TITLE}\n\nOne.\n\nTwo.\n\nThree.\n")
            calls = []

            def wordpress(path, fields=None):
                calls.append((path, fields))
                return self.post(featured)

            def run(*args, **_):
                if args[0] == "rsvg-convert":
                    Path(args[args.index("-o") + 1]).write_bytes(b"png")
                return "https://blog.frostwire.com/2026/12/30/jlibtorrent-2-1-3-6/"

            with mock.patch.object(release, "wordpress", side_effect=wordpress), \
                    mock.patch.object(release, "run", side_effect=run), \
                    mock.patch.object(release, "markdown_html", return_value="<p>x</p>"), \
                    mock.patch.object(release, "x_share_tool", return_value=Path("x")), \
                    mock.patch.object(release, "page_loads"), \
                    mock.patch.object(release, "upload_media", return_value={"ID": 901}) as upload:
                r.execute("blog")
            return calls, upload

    def test_a_post_without_its_card_gets_one(self):
        calls, upload = self.blog("https://frostwire.wordpress.com/wp-content/uploads/2026/12/jlibtorrent-featured.png")
        self.assertEqual("jlibtorrent-2-1-3-6-featured.png", upload.call_args.args[0].name)
        self.assertIn(("posts/77", {"featured_image": 901}), calls)

    def test_a_post_with_its_card_keeps_it(self):
        _, upload = self.blog("https://frostwire.wordpress.com/wp-content/uploads/2026/12/jlibtorrent-2-1-3-6-featured.png")
        upload.assert_not_called()


if __name__ == "__main__":
    unittest.main()
