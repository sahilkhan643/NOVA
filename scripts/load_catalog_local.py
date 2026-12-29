"""Small read-only load probe for the disposable browser environment."""
import concurrent.futures
import json
import os
import statistics
import subprocess
import time
import urllib.request
from urllib.parse import urlparse

root = os.environ.get("NOVA_E2E_API_ROOT", "")
url = urlparse(root)
if os.environ.get("NOVA_ISOLATED_TEST_DATABASE") != "true" or url.hostname != "127.0.0.1" or url.scheme != "http":
    raise SystemExit("Run only from the isolated browser test runner.")

def sample(_):
    start = time.perf_counter()
    try:
        with urllib.request.urlopen(root + "/products?size=48&q=serum", timeout=10) as response:
            response.read()
            ok = response.status == 200
    except OSError:
        ok = False
    return time.perf_counter() - start, ok

def process_sample():
    pid = os.environ.get("NOVA_E2E_BACKEND_PID")
    if not pid or not pid.isdigit():
        return "unavailable"
    return subprocess.check_output(["ps", "-p", pid, "-o", "%cpu=,rss="], text=True).strip()

before = process_sample()
start = time.perf_counter()
with concurrent.futures.ThreadPoolExecutor(max_workers=8) as pool:
    results = list(pool.map(sample, range(100)))
elapsed = time.perf_counter() - start
times = sorted(t * 1000 for t, _ in results)
print(json.dumps({"requests": len(results), "workers": 8, "seconds": round(elapsed, 3),
                  "requests_per_second": round(len(results) / elapsed, 1),
                  "p50_ms": round(statistics.median(times), 1), "p95_ms": round(times[94], 1),
                  "errors": sum(not ok for _, ok in results),
                  "backend_cpu_percent_and_rss_kib_before": before,
                  "backend_cpu_percent_and_rss_kib_after": process_sample()}, indent=2))
