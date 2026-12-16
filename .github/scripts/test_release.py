"""Offline release checks. Run python3 -B -m unittest discover -s .github/scripts."""
import unittest

from verify_release_jars import check_thread_backend


class ThreadBackendTest(unittest.TestCase):
    def test_linked_backend(self):
        for fmt, expected in [('elf', 'pthread'), ('macho', 'pthread'), ('pe', 'win')]:
            for backends in [[], ['none'], ['pthread'], ['win'], ['none', expected], ['win', 'pthread']]:
                with self.subTest(fmt=fmt, backends=backends):
                    data = b''.join(b'crypto/threads_' + b.encode() + b'.c\x00' for b in backends)
                    problems = []
                    check_thread_backend(data, fmt, 'test', problems)
                    self.assertEqual(bool(problems), backends != [expected])


class SwigStatusTest(unittest.TestCase):
    def test_missing_checkout_fails_swig_only(self):
        import os
        import subprocess
        import tempfile
        from pathlib import Path

        with tempfile.TemporaryDirectory() as home:
            for arch in ('arm64', 'x86_64'):
                with self.subTest(arch=arch):
                    result = subprocess.run(
                        ['bash', f'build-macos-{arch}.sh', '--swig-only'],
                        cwd=Path(__file__).resolve().parents[2] / 'swig',
                        env=dict(os.environ, HOME=home), capture_output=True, text=True)
                    self.assertNotEqual(result.returncode, 0)
                    self.assertIn(f'{home}/src/libtorrent', result.stderr)


class ManifestTest(unittest.TestCase):
    def test_manifest_must_cover_every_asset_exactly_once(self):
        import hashlib
        from pathlib import Path
        import tempfile
        from verify_release_jars import release_files, check_checksums

        version = '2.1.3.4'
        with tempfile.TemporaryDirectory() as dest:
            manifest = Path(dest) / 'SHA256SUMS.txt'
            lines = []
            for name in sorted(release_files(version)):
                data = name.encode()
                (Path(dest) / name).write_bytes(data)
                lines.append(f'{hashlib.sha256(data).hexdigest()}  {name}\n')
            self.assertEqual(len(lines), 13)
            manifest.write_text(''.join(lines))
            check_checksums(dest, version)
            for bad in (lines[1:], lines * 2, lines + ['unexpected\n'], lines[::-1] + ['0' * 64 + '  ../extra']):
                manifest.write_text(''.join(bad))
                with self.assertRaises(ValueError):
                    check_checksums(dest, version)
            manifest.write_text(''.join(lines))
            (Path(dest) / name).write_bytes(b'changed')
            with self.assertRaisesRegex(ValueError, 'checksum mismatch'):
                check_checksums(dest, version)


class DraftTest(unittest.TestCase):
    def test_only_matching_draft_can_receive_assets(self):
        import json
        import os
        from pathlib import Path
        import subprocess
        import tempfile

        script = Path(__file__).with_name('attach_draft.sh').resolve()
        tag, sha, other = 'release/2.1.3.4', 'a' * 40, 'b' * 40
        with tempfile.TemporaryDirectory() as dest:
            root = Path(dest)
            for command, body in {
                'git': 'echo "$REF"',
                'gh': '''case "$1 $2" in
                    "api --paginate") echo "$EXISTING"; exit "$LOOKUP" ;;
                    "release view") echo "$META" ;;
                    "release create") echo create ;;
                    "release upload") echo upload ;;
                    *) exit 99 ;;
                esac''',
            }.items():
                f = root / command
                f.write_text('#!/bin/bash\n' + body + '\n')
                f.chmod(0o700)
            for draft, target, ref, existing, lookup, allowed in [
                (True, sha, '', '', '0', True),
                (True, sha, sha, '1', '0', True),
                (False, sha, sha, '1', '0', False),
                (True, other, '', '1', '0', False),
                (True, sha, other, '1', '0', False),
                (True, sha, '', '', '1', False),
            ]:
                env = dict(os.environ, PATH=dest + ':' + os.environ['PATH'], TAG=tag, GITHUB_SHA=sha,
                           REF=ref, EXISTING=existing, LOOKUP=lookup,
                           META=json.dumps(dict(isDraft=draft, targetCommitish=target, tagName=tag)))
                result = subprocess.run(['bash', str(script)], cwd=dest, env=env, capture_output=True, text=True)
                self.assertEqual(result.returncode == 0, allowed, result.stderr)
                self.assertEqual('upload' in result.stdout, allowed)
                self.assertEqual('create' in result.stdout, allowed and not existing)
