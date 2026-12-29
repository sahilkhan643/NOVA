#!/usr/bin/env python3
"""Read-only source/target PostgreSQL comparison; never writes or restores data."""
from __future__ import annotations

import argparse
import json
import os
import re
import subprocess
from datetime import datetime, timezone
from pathlib import Path
from urllib.parse import parse_qs, unquote, urlparse


def connection(prefix: str) -> dict[str, str]:
    raw = os.environ.get(f"{prefix}_DB_URL", "")
    username = os.environ.get(f"{prefix}_DB_USERNAME", "")
    password = os.environ.get(f"{prefix}_DB_PASSWORD", "")
    if not all((raw, username, password)):
        raise RuntimeError(f"{prefix}_DB_URL, {prefix}_DB_USERNAME, and {prefix}_DB_PASSWORD are required")
    if raw.startswith("jdbc:"):
        raw = raw[5:]
    parsed = urlparse(raw)
    if parsed.scheme not in ("postgres", "postgresql") or not parsed.hostname:
        raise RuntimeError(f"{prefix}_DB_URL must be a PostgreSQL JDBC/URL value")
    dbname = unquote(parsed.path.lstrip("/"))
    if not dbname:
        raise RuntimeError(f"{prefix}_DB_URL must include a database name")
    query = parse_qs(parsed.query)
    env = os.environ.copy()
    env.update({
        "PGHOST": parsed.hostname,
        "PGPORT": str(parsed.port or 5432),
        "PGDATABASE": dbname,
        "PGUSER": username,
        "PGPASSWORD": password,
        "PGCONNECT_TIMEOUT": os.environ.get("PGCONNECT_TIMEOUT", "12"),
        "PGOPTIONS": "-c default_transaction_read_only=on",
    })
    if query.get("sslmode"):
        env["PGSSLMODE"] = query["sslmode"][0]
    if query.get("sslrootcert"):
        env["PGSSLROOTCERT"] = unquote(query["sslrootcert"][0])
    return {"name": prefix, "dbname": dbname, "host": parsed.hostname, "env": env}


def psql(db: dict[str, str], sql: str) -> list[str]:
    result = subprocess.run(["psql", "-X", "-v", "ON_ERROR_STOP=1", "-A", "-t", "-F", "\t", "-c", sql],
                            env=db["env"], check=False, capture_output=True, text=True)
    if result.returncode:
        message = result.stderr.lower()
        if "password authentication failed" in message or "no password supplied" in message:
            reason = "database authentication failed; check the private username and password"
        elif "could not translate host name" in message or "connection timed out" in message or "no route to host" in message:
            reason = "database host could not be reached"
        else:
            reason = "read-only PostgreSQL query failed"
        raise RuntimeError(f"{db['name']} inspection failed: {reason}")
    return [line for line in result.stdout.splitlines() if line.strip()]


def records(db: dict[str, str], sql: str) -> list[list[str]]:
    return [line.split("\t") for line in psql(db, sql)]


def inspect(db: dict[str, str]) -> dict:
    version = psql(db, "SELECT current_setting('server_version')")[0]
    schemas = psql(db, "SELECT schema_name FROM information_schema.schemata WHERE schema_name <> 'information_schema' AND schema_name !~ '^pg_' ORDER BY schema_name")
    tables = psql(db, "SELECT table_name FROM information_schema.tables WHERE table_schema='public' AND table_type='BASE TABLE' ORDER BY table_name")
    counts = {}
    for table in tables:
        if not re.fullmatch(r"[A-Za-z_][A-Za-z_0-9$]*", table):
            raise RuntimeError(f"Unexpected table identifier returned by PostgreSQL: {table!r}")
        counts[table] = int(psql(db, f'SELECT count(*) FROM public."{table}"')[0])
    flyway = []
    if "flyway_schema_history" in tables:
        rows = records(db, """
            SELECT installed_rank::text, COALESCE(version,''), COALESCE(script,''),
                   COALESCE(checksum::text,''), success::text
            FROM public.flyway_schema_history ORDER BY installed_rank::integer
        """)
        flyway = [tuple(row) for row in rows]
    columns = records(db, """
        SELECT table_name, ordinal_position::text, column_name, data_type, is_nullable,
               COALESCE(column_default, '')
        FROM information_schema.columns
        WHERE table_schema='public' ORDER BY table_name, ordinal_position
    """)
    constraints = records(db, """
        SELECT t.relname, c.conname, c.contype::text, pg_get_constraintdef(c.oid, true)
        FROM pg_constraint c
        JOIN pg_class t ON t.oid=c.conrelid
        JOIN pg_namespace n ON n.oid=t.relnamespace
        WHERE n.nspname='public' ORDER BY t.relname, c.conname
    """)
    indexes = records(db, """
        SELECT tablename, indexname, indexdef
        FROM pg_indexes WHERE schemaname='public' ORDER BY tablename, indexname
    """)
    sequence_rows = records(db, """
        SELECT c.relname, s.seqtypid::regtype::text, s.seqstart::text, s.seqmin::text,
               s.seqmax::text, s.seqincrement::text, s.seqcache::text, s.seqcycle::text
        FROM pg_class c
        JOIN pg_namespace n ON n.oid=c.relnamespace
        JOIN pg_sequence s ON s.seqrelid=c.oid
        WHERE n.nspname='public' AND c.relkind='S'
        ORDER BY c.relname
    """)
    sequences = []
    for sequence in sequence_rows:
        name = sequence[0]
        if not re.fullmatch(r"[A-Za-z_][A-Za-z_0-9$]*", name):
            raise RuntimeError(f"Unexpected sequence identifier returned by PostgreSQL: {name!r}")
        state = records(db, f'SELECT last_value::text, is_called::text FROM public."{name}"')
        sequences.append(sequence + state[0])
    views = records(db, """
        SELECT table_name, view_definition FROM information_schema.views
        WHERE table_schema='public' ORDER BY table_name
    """)
    return {"host": db["host"], "database": db["dbname"], "postgres_version": version,
            "non_system_schemas": schemas, "public_table_counts": counts,
            "public_objects": {"columns": columns, "constraints": constraints, "indexes": indexes,
                               "sequences": sequences, "views": views},
            "flyway_history": flyway}


def compare_objects(source: dict, target: dict) -> dict:
    result = {}
    for kind in source["public_objects"]:
        left = source["public_objects"][kind]
        right = target["public_objects"][kind]
        left_set = {tuple(item) for item in left}
        right_set = {tuple(item) for item in right}
        result[kind] = {
            "source_count": len(left),
            "target_count": len(right),
            "match": left_set == right_set,
            "source_only": [list(item) for item in sorted(left_set - right_set)],
            "target_only": [list(item) for item in sorted(right_set - left_set)],
        }
    return result


def write_report(path: str, report: dict) -> Path:
    report_path = Path(path).resolve()
    report_path.write_text(json.dumps(report, indent=2) + "\n", encoding="utf-8")
    report_path.chmod(0o600)
    return report_path


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--inspect", action="store_true", help="connect to both databases using read-only PostgreSQL sessions")
    parser.add_argument("--report", default="database-migration-dry-run.json")
    args = parser.parse_args()
    if not args.inspect:
        print("Plan only. No database connection made.")
        print("To compare public tables, columns, constraints, indexes, sequences, views, and Flyway history, run with --inspect after setting source/target DB connection variables.")
        print("The --inspect path uses read-only PostgreSQL sessions and never runs DDL, DML, pg_restore, or Flyway.")
        return 0
    source = inspect(connection("SOURCE"))
    target_db = None
    try:
        target_db = connection("TARGET")
        target = inspect(target_db)
    except RuntimeError as error:
        target = {"host": target_db["host"] if target_db else None,
                  "database": target_db["dbname"] if target_db else None,
                  "inspection_status": "failed", "error": str(error),
                  "public_table_counts": None, "public_objects": None, "flyway_history": None}
        report = {"captured_at_utc": datetime.now(timezone.utc).isoformat(), "source": source, "target": target,
                  "table_count_mismatches": None, "flyway_checksums_match": None,
                  "dry_run_status": "blocked", "data_restore_performed": False,
                  "primary_database_switched": False}
        report_path = write_report(args.report, report)
        print(f"Read-only comparison saved: {report_path}")
        print(f"Source public tables: {len(source['public_table_counts'])}; target inspection failed: {target['error']}")
        print("No restore or primary database switch was performed.")
        return 2
    source_counts, target_counts = source["public_table_counts"], target["public_table_counts"]
    names = sorted(set(source_counts) | set(target_counts))
    mismatches = {name: {"source": source_counts.get(name), "target": target_counts.get(name)}
                  for name in names if source_counts.get(name) != target_counts.get(name)}
    missing_tables = sorted(set(source_counts) - set(target_counts))
    target_only_tables = sorted(set(target_counts) - set(source_counts))
    object_comparison = compare_objects(source, target)
    flyway_match = source["flyway_history"] == target["flyway_history"]
    report = {"captured_at_utc": datetime.now(timezone.utc).isoformat(), "source": source, "target": target,
              "table_count_mismatches": mismatches,
              "missing_target_tables": missing_tables,
              "target_only_tables": target_only_tables,
              "public_object_comparison": object_comparison,
              "flyway_checksums_match": flyway_match,
              "dry_run_status": "review_required", "data_restore_performed": False,
              "primary_database_switched": False}
    report_path = write_report(args.report, report)
    print(f"Read-only comparison saved: {report_path}")
    print(f"Source public tables: {len(source_counts)}; target public tables: {len(target_counts)}")
    print(f"Count mismatches: {len(mismatches)}")
    print(f"Target tables missing from source: {len(missing_tables)}; target-only tables: {len(target_only_tables)}")
    print("Public object count comparison: " + ", ".join(
        f"{kind} {item['source_count']} source/{item['target_count']} target"
        for kind, item in object_comparison.items()))
    print(f"Flyway history/checksum lists match: {report['flyway_checksums_match']}")
    print("Review the report before any data restore; this utility does not migrate data.")
    return 0 if not mismatches and report["flyway_checksums_match"] else 2


if __name__ == "__main__":
    raise SystemExit(main())
