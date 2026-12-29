#!/usr/bin/env python3
"""Read-only synthetic AI probes against the local FastAPI and Spring services."""

import json
import time
from urllib.error import HTTPError, URLError
from urllib.request import Request, build_opener, ProxyHandler

AI = "http://127.0.0.1:8001/api/v1"
SPRING = "http://127.0.0.1:8081/api/v1"
client = build_opener(ProxyHandler({}))


def probe(name, url, data=None, required=()):
    start = time.perf_counter()
    body = None if data is None else json.dumps(data).encode()
    request = Request(url, data=body, headers={"Content-Type": "application/json"} if body else {})
    try:
        with client.open(request, timeout=50) as response:
            result = json.load(response)
            ok = response.status == 200 and all(field in result for field in required)
            return {"probe": name, "status": response.status, "schema_ok": ok,
                    "model": result.get("modelVersion"), "provider": result.get("provider"),
                    "ms": round((time.perf_counter() - start) * 1000)}
    except HTTPError as error:
        return {"probe": name, "status": error.code, "schema_ok": False}
    except (URLError, TimeoutError, ValueError, OSError):
        return {"probe": name, "status": "unavailable", "schema_ok": False}


candidates = [
    {"id": 101, "slug": "audit-a", "name": "Test serum", "brand": "Test",
     "category": "Skincare", "description": "Synthetic serum", "price": 20, "currency": "INR"},
    {"id": 102, "slug": "audit-b", "name": "Test cream", "brand": "Test",
     "category": "Skincare", "description": "Synthetic cream", "price": 30, "currency": "INR"},
]
results = [
    probe("FastAPI health", AI + "/health", required=("status", "provider")),
    probe("FastAPI advisor", AI + "/advisor/recommendations",
          {"query": "serum", "currency": "INR", "candidates": candidates}, ("recommendations", "modelVersion")),
    probe("FastAPI budget", AI + "/budget/suggestions",
          {"availableAmount": 40, "currency": "INR", "priorities": "serum", "candidates": candidates}, ("options", "modelVersion")),
    probe("FastAPI comparison", AI + "/comparison/verdict",
          {"priorities": "price", "candidates": candidates}, ("recommendedProductId", "modelVersion")),
    probe("FastAPI review insights", AI + "/review-intelligence/insights",
          {"productName": "Test serum", "reviews": [{"id": 1, "rating": 5, "title": "Test", "body": "Easy to use."}]},
          ("aspects", "modelVersion")),
    probe("FastAPI order support", AI + "/order-support/answer",
          {"orderNumber": "TEST-001", "status": "PLACED", "currency": "INR", "total": 20,
           "createdAt": "2026-12-16T00:00:00Z", "items": [], "question": "What is the order status?"},
          ("answer", "modelVersion")),
    probe("Spring advisor", SPRING + "/ai/advisor/recommendations",
          {"query": "daily essentials", "currency": "INR", "limit": 2}, ("recommendations",)),
]
try:
    with client.open(SPRING + "/products?size=2", timeout=10) as response:
        products = json.load(response)["content"]
    if len(products) < 2:
        raise ValueError("Two public products required")
    results.append(probe("Spring comparison", SPRING + "/comparison/verdict",
                         {"productIds": [p["id"] for p in products[:2]], "priorities": "price"}, ("summary",)))
    results.append(probe("Spring review insights", SPRING + "/products/" + str(products[0]["id"]) + "/review-insights",
                         required=("aspects",)))
except (HTTPError, URLError, TimeoutError, ValueError, KeyError, OSError):
    results.append({"probe": "Spring catalogue fixture", "status": "unavailable", "schema_ok": False})

print(json.dumps(results, indent=2))
raise SystemExit(0 if all(result["schema_ok"] for result in results) else 1)
