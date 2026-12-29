from __future__ import annotations

import json
import logging
import os
import threading
import time
from collections import deque
from typing import Any
from urllib.error import HTTPError, URLError
from urllib.request import Request, urlopen


logger = logging.getLogger("nova.openai")
API_URL = "https://api.openai.com/v1/responses"
MODEL = os.getenv("OPENAI_MODEL", "gpt-4o-mini").strip() or "gpt-4o-mini"
PROVIDER = os.getenv("NOVA_AI_PROVIDER", "openai").strip().lower()
try:
    MAX_REQUESTS_PER_MINUTE = max(1, min(120, int(os.getenv("NOVA_AI_OPENAI_RPM", "30"))))
except ValueError:
    MAX_REQUESTS_PER_MINUTE = 30
def bounded_setting(name: str, default: int, minimum: int, maximum: int) -> int:
    try:
        return max(minimum, min(maximum, int(os.getenv(name, str(default)))))
    except ValueError:
        return default


PROVIDER_TIMEOUT = bounded_setting("NOVA_AI_TIMEOUT_SECONDS", 35, 1, 60)
MAX_OUTPUT_TOKENS = bounded_setting("NOVA_AI_MAX_OUTPUT_TOKENS", 900, 64, 1500)
_request_times: deque[float] = deque()
_rate_lock = threading.Lock()


def enabled() -> bool:
    return PROVIDER == "openai" and bool(os.getenv("OPENAI_API_KEY", "").strip())


def structured_response(name: str, schema: dict[str, Any], instructions: str, data: dict[str, Any]) -> dict[str, Any] | None:
    api_key = os.getenv("OPENAI_API_KEY", "").strip()
    if PROVIDER != "openai" or not api_key:
        return None
    now = time.monotonic()
    with _rate_lock:
        while _request_times and now - _request_times[0] >= 60:
            _request_times.popleft()
        if len(_request_times) >= MAX_REQUESTS_PER_MINUTE:
            logger.warning("OpenAI request skipped because the local request limit was reached")
            return None
        _request_times.append(now)

    body = json.dumps({
        "model": MODEL,
        "instructions": instructions,
        "input": json.dumps(data, ensure_ascii=False, separators=(",", ":")),
        "store": False,
        "max_output_tokens": MAX_OUTPUT_TOKENS,
        "text": {"format": {"type": "json_schema", "name": name, "strict": True, "schema": schema}},
    }).encode("utf-8")
    request = Request(API_URL, data=body, headers={
        "Authorization": f"Bearer {api_key}",
        "Content-Type": "application/json",
    }, method="POST")

    try:
        with urlopen(request, timeout=PROVIDER_TIMEOUT) as response:
            payload = json.loads(response.read().decode("utf-8"))
    except HTTPError as error:
        # Never log the provider body: it can echo prompt content or request metadata.
        logger.warning("OpenAI request failed with HTTP status %s", error.code)
        return None
    except (URLError, TimeoutError, OSError, json.JSONDecodeError):
        logger.warning("OpenAI request failed before a usable response was received")
        return None

    if payload.get("status") in {"incomplete", "failed"}:
        logger.warning("OpenAI returned a non-complete response")
        return None
    for item in payload.get("output", []):
        if item.get("type") != "message":
            continue
        for content in item.get("content", []):
            if content.get("type") == "refusal":
                return None
            if content.get("type") == "output_text":
                try:
                    result = json.loads(content.get("text", ""))
                except json.JSONDecodeError:
                    return None
                return result if isinstance(result, dict) else None
    return None


def model_version() -> str:
    return f"openai:{MODEL}"
