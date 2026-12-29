import os
import unittest
from unittest.mock import patch
from urllib.error import URLError
from app import openai_provider as provider


class ProviderTests(unittest.TestCase):
    def setUp(self):
        provider._request_times.clear()

    @patch.dict(os.environ, {"OPENAI_API_KEY": "test-only"})
    @patch.object(provider, "PROVIDER", "openai")
    @patch.object(provider, "urlopen", side_effect=URLError("test outage"))
    def test_outage_and_local_quota(self, send):
        with patch.object(provider, "MAX_REQUESTS_PER_MINUTE", 1):
            self.assertIsNone(provider.structured_response("test", {}, "test", {}))
            self.assertIsNone(provider.structured_response("test", {}, "test", {}))
        self.assertEqual(send.call_count, 1)
        self.assertEqual(send.call_args.kwargs["timeout"], provider.PROVIDER_TIMEOUT)

    def test_settings_are_bounded(self):
        with patch.dict(os.environ, {"TEST_SETTING": "99999"}):
            self.assertEqual(provider.bounded_setting("TEST_SETTING", 5, 1, 60), 60)
        with patch.dict(os.environ, {"TEST_SETTING": "invalid"}):
            self.assertEqual(provider.bounded_setting("TEST_SETTING", 5, 1, 60), 5)


if __name__ == "__main__":
    unittest.main()
