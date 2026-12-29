#!/usr/bin/env python3
"""Compare the existing local NOVA Flyway history to repository SQL in a read-only session."""

import json
import os
from pathlib import Path
import re
import subprocess
import zlib

ROOT = Path(__file__).resolve().parent.parent
env = {key: value for key, value in os.environ.items() if not key.startswith("PG")}
env.update(PGHOST="127.0.0.1", PGPORT="5432", PGDATABASE="nova",
           PGUSER=os.environ.get("USER", ""), PGSSLMODE="disable", PGCONNECT_TIMEOUT="5",
           PGOPTIONS="-c default_transaction_read_only=on -c statement_timeout=10000")
query = """SELECT coalesce(json_agg(json_build_object(
    'version', version, 'script', script, 'checksum', checksum, 'success', success
) ORDER BY installed_rank), '[]'::json) FROM flyway_schema_history"""
try:
    result = subprocess.run(["psql", "-X", "-w", "-At", "-v", "ON_ERROR_STOP=1", "-c", query],
                            env=env, capture_output=True, text=True, timeout=15, check=True)
    history = json.loads(result.stdout)
except (OSError, ValueError, subprocess.SubprocessError):
    raise SystemExit("Local read-only Flyway inspection failed")

files = {path.name: path for path in (ROOT / "backend/src/main/resources/db/migration").glob("V*__*.sql")}


def flyway_checksum(path):
    crc = 0
    for line in path.read_text(encoding="utf-8-sig").splitlines():
        crc = zlib.crc32(line.encode("utf-8"), crc)
    return crc if crc < 2**31 else crc - 2**32


applied = [item for item in history if item["version"] is not None and item["success"]]
errors = []
for item in applied:
    file = files.get(item["script"])
    if file is None:
        errors.append({"version": item["version"], "issue": "script_missing"})
    elif flyway_checksum(file) != item["checksum"]:
        errors.append({"version": item["version"], "issue": "checksum_mismatch"})
used = {item["script"] for item in applied}
pending = sorted((name for name in files if name not in used),
                 key=lambda name: int(re.match(r"V(\d+)", name).group(1)))
print(json.dumps({"applied_successful": len(applied), "failed_history": sum(not item["success"] for item in history),
                  "checksum_issues": errors, "repository_scripts_not_applied": pending}, indent=2))
