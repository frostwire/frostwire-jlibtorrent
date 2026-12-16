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
