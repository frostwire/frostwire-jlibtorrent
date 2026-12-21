#!/usr/bin/env python3
"""
Release jlibtorrent end to end: build, verify, publish, Maven, blog post, tweet.

    make release                  # the plan and the preflight checks; changes nothing
    make release GO=1             # run every phase not done yet, asking before each public step
    make release-blog             # only the blog phase
    make release GO=1 PHASE=blog BLOG_URL=URL   # record a post made by hand

The Makefile passes build.gradle's version (VERSION= for another) to this script.

A release is not done until its post is on blog.frostwire.com. The post is written before the
release starts: preflight refuses to go on without a committed RELEASE-<version>-blog-post.md
(title on the first line as "# ..."), so the announcement cannot be forgotten at the end.

Phases, in order (state in .release/<version>/, one file per finished phase):

    preflight  version in build.gradle, dated changelog entry, the post written and committed,
               clean tracked tree on origin/master, gh and WordPress access
    build      runs build-release.yml, which creates the draft release release/<version>
    verify     downloads the draft's assets and runs verify_release_jars.py --checksums
    publish    publishes the draft (asks), waits for publish.yml (GitHub Packages and
               dl.frostwire.com/maven) and checks maven-metadata.xml serves the version
    blog       posts the RELEASE file on blog.frostwire.com (asks), adds its "Post to X" buttons
               (frostwire-tools bin/blog-x-share) and records its URL
    tweet      writes tweet.txt (at most 280 characters) for @frostwire; posting it stays a
               human step, after checking the X account in the browser
    final      refuses to report the release done without the post's URL

The WordPress token comes from $FW_WORDPRESS_TOKEN or the macOS Keychain item
frostwire-cli-wordpress (the one the FrostWire CLI release uses). Python 3.9+, stdlib only;
the blog phase also needs pandoc to turn the Markdown post into HTML and rsvg-convert (librsvg)
to draw the post's featured image, a card with the version (make release-card shows it).
"""
import argparse
import html
import random
import textwrap
import uuid
import datetime
import json
import os
import re
import shutil
import ssl
import subprocess
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
REPO = "frostwire/frostwire-jlibtorrent"
SITE = "https://public-api.wordpress.com/rest/v1.1/sites/2359367/"
SITE_ID = 2359367
# The featured image: a card with the version, drawn for each release (see card_svg).
CARD_WIDTH, CARD_HEIGHT = 1200, 630
CARD_LINE = 48  # characters per subtitle line
CATEGORIES = "jlibtorrent,releases"
MAVEN_METADATA = "https://dl.frostwire.com/maven/com/frostwire/jlibtorrent/maven-metadata.xml"
PHASES = ("preflight", "build", "verify", "publish", "blog", "tweet", "final")
TWEET_LIMIT = 280
TWEET_URL_LENGTH = 23  # X counts every link as 23 characters


class ReleaseError(SystemExit):
    """A phase cannot go on; the message says what to do."""


def require(condition, message):
    """Stop the release with message unless condition holds."""
    if not condition:
        raise ReleaseError(message)


def run(*args, cwd=ROOT):
    """Run a command, return its stripped stdout, raise on failure."""
    return subprocess.run(args, cwd=cwd, check=True, text=True, capture_output=True).stdout.strip()


# ---------------------------------------------------------------------------------------------
# Checks on the repository (pure functions, tested in .github/scripts/test_release_driver.py)
# ---------------------------------------------------------------------------------------------

def check_version(version):
    """Return a problem with the version string, or None. Releases are four numbers."""
    if not re.fullmatch(r"\d+\.\d+\.\d+\.\d+", version):
        return f"{version!r} is not a release version (x.y.z.w)"
    return None


def gradle_version(build_gradle):
    """The fallback version in build.gradle (version = ... ?: 'x.y.z.w')."""
    match = re.search(r"^version\s*=.*'(\d+(?:\.\d+)+)'", build_gradle, re.M)
    return match.group(1) if match else None


def check_changelog(changelog, version, today=None):
    """Return a problem with changelog.txt's top entry, or None.

    The top entry must be this version with a date, "2.1.3.5 (2026-12-20)", not later than
    today: an "(unreleased)" header means the notes were not finished.
    """
    first = changelog.lstrip("\n").split("\n", 1)[0].strip()
    match = re.fullmatch(r"(\S+) \((\d{4}-\d{2}-\d{2})\)", first)
    if not match:
        return f"changelog.txt starts with {first!r}; expected '{version} (YYYY-MM-DD)'"
    if match.group(1) != version:
        return f"changelog.txt's top entry is {match.group(1)}, not {version}"
    date = datetime.date.fromisoformat(match.group(2))
    if date > (today or datetime.date.today()):
        return f"changelog.txt dates {version} in the future ({date})"
    return None


def post_path(version, root=ROOT):
    """Where the release's blog post lives: RELEASE-<version>-blog-post.md at the repo root."""
    return root / f"RELEASE-{version}-blog-post.md"


def parse_post(text, version):
    """Split a post into (title, body) and check it; raise ReleaseError when it is not ready.

    The first line is the title as "# ...", and it names the version. The body has at least
    three paragraphs, so a stub does not go out as the announcement.
    """
    lines = text.lstrip("\n").split("\n")
    require(lines and lines[0].startswith("# "), "The post must start with its title as '# ...'")
    title = lines[0][2:].strip()
    require(version in title, f"The post's title must name {version}: {title!r}")
    body = "\n".join(lines[1:]).strip()
    paragraphs = [p for p in re.split(r"\n\s*\n", body) if p.strip()]
    require(len(paragraphs) >= 3, "The post is too short: write at least three paragraphs")
    require("TODO" not in body and "TBD" not in body, "The post still has a TODO or TBD")
    return title, body


def release_notes(title, body, url):
    """The GitHub release's notes: a link to the blog post, then the post's text."""
    return f"**Blog post:** [{title}]({url})\n\n{body.strip()}\n"


def card_lines(title, version):
    """The card's subtitle: the post's title after the version, at most two lines."""
    rest = title.split(version, 1)[-1].strip(" :-")
    rest = rest[:1].upper() + rest[1:]
    lines = textwrap.wrap(rest, CARD_LINE)
    if len(lines) > 2:
        lines = [lines[0], textwrap.shorten(" ".join(lines[1:]), CARD_LINE, placeholder="...")]
    return lines


def card_svg(version, title):
    """The post's featured image as SVG, 1200x630: "FROSTWIRE", "jlibtorrent", the version and the
    rest of the title on the left, a peer network around a hub on the right. The network is drawn
    from the version, so a release always gets the same card."""
    rng = random.Random(version)
    hub = (900, 315)
    nodes = []
    while len(nodes) < 46:
        x, y = rng.uniform(640, 1170), rng.uniform(50, 600)
        if (x - hub[0]) ** 2 + (y - hub[1]) ** 2 > 60 ** 2:
            nodes.append((round(x), round(y), round(rng.uniform(4, 8), 1)))
    lines = [(hub, node) for node in rng.sample(nodes, 18)]
    for a in nodes:
        near = sorted(nodes, key=lambda b: (a[0] - b[0]) ** 2 + (a[1] - b[1]) ** 2)[1:3]
        lines += [(a, b) for b in near]
    edges = "".join(f'<line x1="{a[0]}" y1="{a[1]}" x2="{b[0]}" y2="{b[1]}"/>' for a, b in lines)
    dots = "".join(f'<circle cx="{x}" cy="{y}" r="{r}"/>' for x, y, r in nodes)
    subtitle = "".join(f'<text x="100" y="{442 + 42 * i}" class="sub">{html.escape(line)}</text>'
                       for i, line in enumerate(card_lines(title, version)))
    bar = 450 + 42 * (len(card_lines(title, version)) - 1)
    font = "Helvetica Neue, Helvetica, Arial, sans-serif"
    return f"""<svg xmlns="http://www.w3.org/2000/svg" width="{CARD_WIDTH}" height="{CARD_HEIGHT}" viewBox="0 0 {CARD_WIDTH} {CARD_HEIGHT}">
<defs>
<linearGradient id="bg" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#0a1a3a"/><stop offset="1" stop-color="#0d2f5c"/></linearGradient>
<radialGradient id="glow" cx="{hub[0]}" cy="{hub[1]}" r="330" gradientUnits="userSpaceOnUse"><stop offset="0" stop-color="#2f7fd0" stop-opacity="0.55"/><stop offset="1" stop-color="#2f7fd0" stop-opacity="0"/></radialGradient>
<style>.sub{{font:400 34px {font};fill:#e8f1fb}}</style>
</defs>
<rect width="{CARD_WIDTH}" height="{CARD_HEIGHT}" fill="url(#bg)"/>
<rect width="{CARD_WIDTH}" height="{CARD_HEIGHT}" fill="url(#glow)"/>
<g stroke="#9fd3ff" stroke-opacity="0.35" stroke-width="1.2">{edges}</g>
<g fill="#a8dcff">{dots}</g>
<circle cx="{hub[0]}" cy="{hub[1]}" r="28" fill="#ffffff"/><circle cx="{hub[0]}" cy="{hub[1]}" r="18" fill="#1e88e5"/>
<rect x="70" y="120" width="6" height="{bar - 120}" fill="#4fc3f7"/>
<text x="100" y="168" style="font:600 28px {font};letter-spacing:5px;fill:#4fc3f7">FROSTWIRE</text>
<text x="96" y="282" style="font:700 104px {font};fill:#ffffff">jlibtorrent</text>
<text x="96" y="386" style="font:700 100px {font};fill:#4fc3f7">{html.escape(version)}</text>
{subtitle}
</svg>
"""


def slug(version):
    """The post's slug, jlibtorrent-2-1-3-5."""
    return "jlibtorrent-" + version.replace(".", "-")


def tweet_text(version, title, url):
    """The release tweet for @frostwire, checked against X's 280 characters."""
    name = f"jlibtorrent {version}"
    if title.startswith(name + ":"):
        headline = f"{name} is out: {title[len(name) + 1:].strip()}"
    elif title.startswith(name):
        headline = title
    else:
        headline = f"{name} is out: {title}"
    text = f"{headline}. Maven: com.frostwire:jlibtorrent:{version}\n{url}"
    length = len(text) - len(url) + TWEET_URL_LENGTH
    if length > TWEET_LIMIT:
        text = f"jlibtorrent {version} is out. Maven: com.frostwire:jlibtorrent:{version}\n{url}"
    return text


def https(url):
    """url with https: WordPress.com answers the blog's post URLs as http://."""
    return "https://" + url[len("http://"):] if url.startswith("http://") else url


def tweet_length(text):
    """Length of text as X counts it (each https:// link is 23 characters)."""
    return len(re.sub(r"https://\S+", "x" * TWEET_URL_LENGTH, text))


# ---------------------------------------------------------------------------------------------
# The release
# ---------------------------------------------------------------------------------------------

class Release:
    """One release's phases and their state under .release/<version>/."""

    def __init__(self, version, yes=False, blog_url=None, root=ROOT):
        problem = check_version(version)
        require(problem is None, problem or "")
        self.version = version
        self.tag = f"release/{version}"
        self.yes = yes
        self.blog_url = blog_url
        self.root = root
        self.state = root / ".release" / version

    # state ---------------------------------------------------------------------------------

    def done(self, phase):
        """Whether phase finished in an earlier run."""
        return (self.state / phase).exists()

    def mark(self, phase):
        """Record phase as finished."""
        self.state.mkdir(parents=True, exist_ok=True)
        (self.state / phase).write_text(datetime.datetime.now().isoformat() + "\n")

    def confirm(self, what):
        """Ask before a public step; --yes answers for the maintainer who already said go."""
        if self.yes:
            return
        answer = input(f"\n{what}\nType {self.version} to go on: ").strip()
        require(answer == self.version, "Cancelled, nothing was done.")

    # phases --------------------------------------------------------------------------------

    def preflight(self):
        """Everything that must hold before anything public happens."""
        require(gradle_version((self.root / "build.gradle").read_text()) == self.version,
                f"Set build.gradle's fallback version to {self.version} first")
        problem = check_changelog((self.root / "changelog.txt").read_text(), self.version)
        require(problem is None, problem or "")
        post = post_path(self.version, self.root)
        require(post.exists(), f"Write {post.name} before releasing (see the 2.1.3.3 post for the shape): "
                               "the release is not done until it is on blog.frostwire.com")
        parse_post(post.read_text(), self.version)
        require(run("git", "ls-files", post.name, cwd=self.root) == post.name,
                f"Commit {post.name} so the post is reviewed with the release")
        require(not run("git", "status", "--porcelain", "--untracked-files=no", cwd=self.root),
                "Commit or stash the tracked changes first")
        run("git", "fetch", "-q", "origin", "master", cwd=self.root)
        require(run("git", "rev-parse", "HEAD", cwd=self.root) == run("git", "rev-parse", "origin/master", cwd=self.root),
                "Release from master as pushed to origin")
        run("gh", "auth", "status")
        if not self.blog_url:
            require(shutil.which("pandoc"), "Install pandoc (brew install pandoc) for the blog phase")
            require(shutil.which("rsvg-convert"), "Install librsvg (brew install librsvg) for the post's card")
            x_share_tool()
            require(wordpress("")["ID"] == SITE_ID, "Check the WordPress token's site")

    def release_info(self):
        """The GitHub release of the tag, or None when it does not exist yet."""
        try:
            return json.loads(run("gh", "release", "view", self.tag, "--repo", REPO, "--json", "isDraft,url"))
        except subprocess.CalledProcessError:
            return None

    def build(self):
        """Run build-release.yml, which builds everything and creates the draft release."""
        if self.release_info():
            print(f"{self.tag} already exists; not building again")
            return
        self.confirm(f"Build {self.tag} on GitHub Actions (one to two hours); it creates a draft release.")
        started = datetime.datetime.now(datetime.timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")
        run("gh", "workflow", "run", "build-release.yml", "--repo", REPO, "--ref", "master",
            "-f", f"release_tag={self.tag}")
        self.watch("build-release.yml", "workflow_dispatch", started)
        require(self.release_info(), f"The build finished but {self.tag} has no release")

    def verify(self):
        """Download the draft's assets and verify every jar, the AAR and the checksums."""
        dist = self.state / "dist"
        dist.mkdir(parents=True, exist_ok=True)
        run("gh", "release", "download", self.tag, "--repo", REPO, "--dir", str(dist), "--clobber",
            "--pattern", "*.jar", "--pattern", "*.aar", "--pattern", "SHA256SUMS.txt")
        print(run(sys.executable, "-I", str(self.root / ".github/scripts/verify_release_jars.py"),
                  str(dist), self.version, "--checksums"))

    def publish(self):
        """Publish the draft, wait for packages and the Maven repository to serve it."""
        info = self.release_info()
        require(info, f"{self.tag} does not exist; run the build phase")
        if info["isDraft"]:
            self.confirm(f"Publish {info['url']} (creates the tag, publishes the packages and the Maven repo).")
            started = datetime.datetime.now(datetime.timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")
            run("gh", "release", "edit", self.tag, "--repo", REPO, "--draft=false", "--latest")
            self.watch("publish.yml", "release", started)
        for _ in range(30):
            if f"<release>{self.version}</release>" in fetch(MAVEN_METADATA):
                return
            time.sleep(20)
        raise ReleaseError(f"{MAVEN_METADATA} does not list {self.version} as the release; rerun publish.yml")

    def blog(self):
        """Post RELEASE-<version>-blog-post.md on blog.frostwire.com, record its URL and put it on the release."""
        url_file = self.state / "blog-url.txt"
        title, body = parse_post(post_path(self.version, self.root).read_text(), self.version)
        if self.blog_url:
            url = self.blog_url
        else:
            html = markdown_html(body)
            (self.state / "blog-post.html").write_text(html)
            try:
                post = wordpress("posts/slug:" + slug(self.version))
            except urllib.error.HTTPError as error:
                require(error.code == 404, f"WordPress answered {error.code}; check the post by hand")
                self.confirm(f"Publish the blog post {title!r} on blog.frostwire.com "
                             f"(HTML in {self.state / 'blog-post.html'}).")
                post = wordpress("posts/new", dict(title=title, content=html, slug=slug(self.version),
                                                   status="publish", categories=CATEGORIES))
            url = https(post["URL"])
            require(post["status"] == "publish" and url.startswith("https://blog.frostwire.com/"),
                    f"Check the post by hand: {post.get('URL')}")
            self.feature(post, title)
            print(run(str(x_share_tool()), "post", str(post["ID"]), "--apply"))
        page_loads(url)
        url_file.write_text(url + "\n")
        self.link_release(title, body, url)
        print(url)

    def feature(self, post, title):
        """Give the post this release's card as its featured image, unless it has it."""
        name = f"{slug(self.version)}-featured"
        if name in (post.get("featured_image") or ""):
            return
        svg, png = self.state / f"{name}.svg", self.state / f"{name}.png"
        self.card(svg, png, title)
        media = upload_media(png)
        wordpress(f"posts/{post['ID']}", {"featured_image": media["ID"]})

    def card(self, svg, png, title):
        """Draw the release's card as SVG and PNG."""
        svg.write_text(card_svg(self.version, title))
        run("rsvg-convert", "-w", str(CARD_WIDTH), "-h", str(CARD_HEIGHT), "-o", str(png), str(svg))

    def link_release(self, title, body, url):
        """Make the GitHub release's notes the post, unless they already link it."""
        current = run("gh", "release", "view", self.tag, "--repo", REPO, "--json", "body", "--jq", ".body")
        if url in current:
            return
        notes = self.state / "release-notes.md"
        notes.write_text(release_notes(title, body, url))
        run("gh", "release", "edit", self.tag, "--repo", REPO, "--notes-file", str(notes))

    def tweet(self):
        """Write tweet.txt; posting it is the maintainer's step."""
        title, _ = parse_post(post_path(self.version, self.root).read_text(), self.version)
        text = tweet_text(self.version, title, (self.state / "blog-url.txt").read_text().strip())
        require(tweet_length(text) <= TWEET_LIMIT, f"The tweet is {tweet_length(text)} characters")
        (self.state / "tweet.txt").write_text(text + "\n")
        print(text)

    def final(self):
        """Report; refuse while the post's URL is missing."""
        url_file = self.state / "blog-url.txt"
        require(url_file.exists(), "Not done: the blog post is not on blog.frostwire.com yet (phase blog)")
        print(f"jlibtorrent {self.version} released.\n"
              f"  release: https://github.com/{REPO}/releases/tag/{self.tag}\n"
              f"  maven:   {MAVEN_METADATA}\n"
              f"  blog:    {url_file.read_text().strip()}\n"
              f"  left by hand: post {self.state / 'tweet.txt'} as @frostwire after checking the account in X")

    # helpers -------------------------------------------------------------------------------

    def watch(self, workflow, event, since):
        """Wait for the run of workflow started by event after since, and require success."""
        for _ in range(60):
            runs = json.loads(run("gh", "run", "list", "--repo", REPO, "--workflow", workflow, "--event", event,
                                  "--limit", "5", "--json", "databaseId,createdAt"))
            runs = [r for r in runs if r["createdAt"] >= since]
            if runs:
                number = str(runs[0]["databaseId"])
                print(f"https://github.com/{REPO}/actions/runs/{number}", flush=True)
                subprocess.run(["gh", "run", "watch", number, "--repo", REPO, "--interval", "60",
                                "--exit-status"], check=False)
                conclusion = run("gh", "run", "view", number, "--repo", REPO, "--json", "conclusion",
                                 "--jq", ".conclusion")
                require(conclusion == "success", f"{workflow} run {number} ended {conclusion}; fix it and rerun")
                return
            time.sleep(10)
        raise ReleaseError(f"No {workflow} run started; check GitHub Actions")

    def plan(self):
        """Print the phases and which are done."""
        print(f"jlibtorrent {self.version} release ({self.state}):")
        for phase in PHASES:
            print(f"  [{'x' if self.done(phase) else ' '}] {phase}: {getattr(Release, phase).__doc__.splitlines()[0]}")

    def execute(self, only=None):
        """Run the phases not done yet in order (or only one), stopping at the first problem."""
        self.state.mkdir(parents=True, exist_ok=True)
        for phase in PHASES:
            if only and phase != only:
                continue
            if phase in ("preflight", "final") or not self.done(phase) or only:
                print(f"== {phase}", flush=True)
                getattr(self, phase)()
                self.mark(phase)


def x_share_tool():
    """frostwire-tools' blog-x-share, which adds the "Post to X" buttons every blog post carries."""
    tool = Path(os.getenv("FROSTWIRE_TOOLS_DIR", Path.home() / "workspace/frostwire-tools")) / "bin/blog-x-share"
    require(tool.is_file(), f"Missing {tool}: clone frostwire-tools or set FROSTWIRE_TOOLS_DIR")
    return tool


def markdown_html(markdown):
    """Markdown (GitHub flavor) to HTML with pandoc."""
    return subprocess.run(["pandoc", "-f", "gfm", "-t", "html", "--wrap=none"], input=markdown, text=True,
                          check=True, capture_output=True).stdout


def tls_context():
    """A TLS context that verifies certificates, also on a python.org Python without its own CAs."""
    context = ssl.create_default_context()
    if not context.get_ca_certs() and not os.getenv("SSL_CERT_FILE") and Path("/etc/ssl/cert.pem").exists():
        context.load_verify_locations("/etc/ssl/cert.pem")
    return context


def wordpress_token():
    """The WordPress.com token, from the environment or the macOS Keychain."""
    token = os.getenv("FW_WORDPRESS_TOKEN")
    if not token:
        try:
            token = run("security", "find-generic-password", "-s", "frostwire-cli-wordpress", "-w")
        except (FileNotFoundError, subprocess.CalledProcessError):
            raise ReleaseError("Set FW_WORDPRESS_TOKEN or add frostwire-cli-wordpress to the Keychain") from None
    require(token, "Empty WordPress token")
    return token


def wordpress(path, fields=None):
    """Call the WordPress.com REST API for blog.frostwire.com."""
    data = urllib.parse.urlencode(fields).encode() if fields else None
    request = urllib.request.Request(SITE + path, data, {"Authorization": "Bearer " + wordpress_token()})
    with urllib.request.urlopen(request, timeout=60, context=tls_context()) as response:
        return json.load(response)


def upload_media(path):
    """Upload a file to blog.frostwire.com's media library; the new item's fields."""
    boundary = uuid.uuid4().hex
    body = (f"--{boundary}\r\nContent-Disposition: form-data; name=\"media[]\"; filename=\"{path.name}\"\r\n"
            f"Content-Type: image/png\r\n\r\n").encode() + path.read_bytes() + f"\r\n--{boundary}--\r\n".encode()
    request = urllib.request.Request(SITE + "media/new", body, {
        "Authorization": "Bearer " + wordpress_token(),
        "Content-Type": f"multipart/form-data; boundary={boundary}"})
    with urllib.request.urlopen(request, timeout=120, context=tls_context()) as response:
        media = json.load(response).get("media") or []
    require(media, f"WordPress did not take {path.name}")
    return media[0]


def fetch(url):
    """GET url and return its text; raise ReleaseError when it does not answer 200."""
    try:
        with urllib.request.urlopen(url, timeout=60, context=tls_context()) as response:
            return response.read().decode("utf-8", "replace")
    except urllib.error.URLError as error:
        raise ReleaseError(f"{url} does not load: {error}") from None


def page_loads(url):
    """Raise ReleaseError unless url answers 200. With curl: WordPress.com answers 403 to Python's
    own HTTP client, whatever its headers, and 200 to curl."""
    try:
        run("curl", "--fail", "--silent", "--show-error", "--location", "--max-time", "60",
            "--output", os.devnull, url)
    except subprocess.CalledProcessError as error:
        raise ReleaseError(f"{url} does not load: {(error.stderr or '').strip()}") from None


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    parser.add_argument("version")
    parser.add_argument("--go", action="store_true", help="run the phases; without it, only the plan and preflight")
    parser.add_argument("--phase", choices=PHASES, help="run only this phase (again)")
    parser.add_argument("--yes", action="store_true", help="do not ask before public steps")
    parser.add_argument("--blog-url", help="record a post already published by hand instead of posting")
    parser.add_argument("--card", action="store_true", help="only draw the post's featured image, to look at it")
    args = parser.parse_args(argv)
    release = Release(args.version, yes=args.yes, blog_url=args.blog_url)
    if args.card:
        title, _ = parse_post(post_path(args.version, release.root).read_text(), args.version)
        release.state.mkdir(parents=True, exist_ok=True)
        name = f"{slug(args.version)}-featured"
        release.card(release.state / f"{name}.svg", release.state / f"{name}.png", title)
        print(release.state / f"{name}.png")
        return
    release.plan()
    if not args.go:
        release.preflight()
        print("Preflight passed. Run again with --go to release.")
        return
    release.execute(args.phase)


if __name__ == "__main__":
    main()
