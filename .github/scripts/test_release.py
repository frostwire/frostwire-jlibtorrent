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
