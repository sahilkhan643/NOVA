#!/usr/bin/env python3
"""Inspect configured Supabase connections using read only PostgreSQL sessions."""

import argparse
import json
import os
import re
import socket
import subprocess
from urllib.parse import parse_qs, urlsplit


def classify_error(message):
    text = message.lower()
    for needles, label in [
        (("tenant or user not found", "tenant/user", "enotfound"), "tenant_or_user_not_found"),
        (("password authentication failed", "no password supplied"), "password_authentication_failed"),
        (("could not translate host", "name or service not known", "nodename nor servname"), "dns_failed"),
        (("network is unreachable", "no route to host", "connection refused", "timeout", "timed out"), "network_unreachable"),
        (("certificate", "ssl error", "ssl connection", "ssl is required"), "tls_failed"),
    ]:
        if any(needle in text for needle in needles):
            return label
    return "connection_or_query_failed"


def inspect(host, port, database, user, password, sslmode):
    result = {"host": host, "port": port, "database": database, "sslmode": sslmode}
    try:
        addresses = socket.getaddrinfo(host, port, type=socket.SOCK_STREAM)
        result["dns_families"] = sorted({"IPv6" if item[0] == socket.AF_INET6 else "IPv4" for item in addresses})
    except socket.gaierror:
        result.update(status="dns_failed")
        return result
    env = {key: value for key, value in os.environ.items() if not key.startswith("PG")}
    env.update(PGHOST=host, PGPORT=str(port), PGDATABASE=database, PGUSER=user,
               PGPASSWORD=password, PGSSLMODE=sslmode, PGCONNECT_TIMEOUT="10",
               PGOPTIONS="-c default_transaction_read_only=on -c statement_timeout=15000")
    if os.environ.get("PGSSLROOTCERT"):
        env["PGSSLROOTCERT"] = os.environ["PGSSLROOTCERT"]
    query = """SELECT json_build_object(
      'read_only', current_setting('transaction_read_only'),
      'server_version', current_setting('server_version'),
      'public_tables', (SELECT count(*) FROM information_schema.tables WHERE table_schema='public' AND table_type='BASE TABLE'),
      'flyway_present', to_regclass('public.flyway_schema_history') IS NOT NULL
    )"""
    try:
        proc = subprocess.run(["psql", "-X", "-w", "-v", "ON_ERROR_STOP=1", "-At", "-c", query],
                              env=env, capture_output=True, text=True, timeout=30)
    except (OSError, subprocess.TimeoutExpired):
        result.update(status="client_unavailable_or_timeout")
        return result
    if proc.returncode:
        result.update(status=classify_error(proc.stderr))
    else:
        result.update(status="connected", schema=json.loads(proc.stdout.strip()))
    return result


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--direct", action="store_true", help="also try the direct host derived from the configured project reference")
    parser.add_argument("--transaction", action="store_true", help="also test the transaction pooler on port 6543")
    args = parser.parse_args()
    raw = os.environ.get("SUPABASE_DB_URL") or os.environ.get("DB_URL", "")
    user = os.environ.get("SUPABASE_DB_USERNAME") or os.environ.get("DB_USERNAME", "")
    password = os.environ.get("SUPABASE_DB_PASSWORD") or os.environ.get("DB_PASSWORD", "")
    try:
        parsed = urlsplit(raw.removeprefix("jdbc:"))
        host, port = parsed.hostname or "", parsed.port or 5432
        mode = parse_qs(parsed.query).get("sslmode", [""])[0]
        database = parsed.path.lstrip("/")
    except ValueError:
        print(json.dumps({"status": "invalid_url"}))
        return 2
    if not (parsed.scheme in ("postgres", "postgresql") and host.endswith((".supabase.com", ".supabase.co"))
            and database and user and password and mode in ("require", "verify-ca", "verify-full")
            and not parsed.username and not parsed.password):
        print(json.dumps({"status": "configuration_incomplete_or_unsafe"}))
        return 2
    pooled = host.endswith(".pooler.supabase.com")
    match = re.fullmatch(r"([A-Za-z_][A-Za-z_0-9]*)\.([a-z0-9]{20})", user) if pooled else None
    report = {"configured_mode": "shared_pooler" if pooled else "direct_or_dedicated",
              "username_has_project_reference": bool(match) if pooled else None,
              "configured": inspect(host, port, database, user, password, mode)}
    if args.direct and match:
        report["derived_direct"] = inspect(f"db.{match.group(2)}.supabase.co", 5432, database, match.group(1), password, mode)
        report["derived_direct"]["host"] = "db.[project-ref].supabase.co"
    if args.transaction and pooled:
        report["transaction_pooler"] = inspect(host, 6543, database, user, password, mode)
    if not pooled and host.startswith("db."):
        report["configured"]["host"] = "db.[project-ref].supabase.co"
    print(json.dumps(report, indent=2))
    return 0 if report["configured"]["status"] == "connected" else 2


if __name__ == "__main__":
    raise SystemExit(main())
