import os
import unittest
from unittest.mock import patch
from fastapi import HTTPException
from app.shopping_plan import authorize, classify, plan, PlanInput


class ShoppingPlanTests(unittest.TestCase):
    @patch.dict(os.environ, {"NOVA_AI_INTERNAL_TOKEN": "a" * 32}, clear=True)
    def test_internal_auth_is_required(self):
        for header in (None, "Bearer wrong"):
            with self.assertRaises(HTTPException) as exc:
                authorize(header)
            self.assertEqual(exc.exception.status_code, 401)
        authorize("Bearer " + "a" * 32)

    @patch.dict(os.environ, {"NOVA_AI_INTERNAL_TOKEN": "a" * 32}, clear=True)
    @patch("app.shopping_plan.openai_provider.structured_response")
    def test_default_never_calls_paid_provider(self, provider):
        result = plan(PlanInput(message="milk under 100"), "Bearer " + "a" * 32)
        self.assertEqual(result.intent, "budget")
        provider.assert_not_called()

    @patch.dict(os.environ, {"NOVA_AI_INTERNAL_TOKEN": "a" * 32, "NOVA_AI_CHAT_OPENAI_APPROVED": "true"}, clear=True)
    @patch("app.shopping_plan.openai_provider.enabled", return_value=True)
    @patch("app.shopping_plan.openai_provider.structured_response", return_value={"intent": "deleteEverything"})
    def test_invalid_or_failed_provider_falls_back(self, provider, enabled):
        self.assertEqual(plan(PlanInput(message="compare milk"), "Bearer " + "a" * 32).intent, "compare")
        provider.return_value = None
        self.assertEqual(plan(PlanInput(message="compare milk"), "Bearer " + "a" * 32).intent, "compare")

    def test_hinglish(self):
        self.assertEqual(classify("cart mein add karo"), "add")
        self.assertEqual(classify("milk sasta dikhao"), "budget")


if __name__ == "__main__":
    unittest.main()
