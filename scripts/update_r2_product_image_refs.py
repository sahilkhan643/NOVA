#!/usr/bin/env python3
"""Prepare or transactionally update Supabase product URLs after verified R2 upload."""
from __future__ import annotations

import argparse
import csv
import hashlib
import json
import os
import subprocess
import sys
from datetime import datetime
from pathlib import Path
from urllib.parse import quote, parse_qs, urlparse

ROOT = Path(__file__).resolve().parents[1]
BACKUPS = ROOT / "NOVA-Backups"
MANIFEST = BACKUPS / "r2-migration-dry-run.csv"
ASSET_MAP = ROOT / "frontend" / "r2-asset-map.json"
PRODUCT_COLUMNS = (
    "id,slug,image_url,image_public_id,image_alt_text,image_source_type,"
    "image_source_reference,image_is_verified,image_is_illustrative,"
    "image_usage_rights_confirmed,image_status,image_moderation_status"
)


def env_values() -> dict[str, str]:
    values: dict[str, str] = {}
    for line in (ROOT / ".env").read_text(encoding="utf-8").splitlines():
        line = line.strip()
        if not line or line.startswith("#") or "=" not in line:
            continue
        key, value = line.removeprefix("export ").split("=", 1)
        value = value.strip()
        if len(value) >= 2 and value[0] == value[-1] and value[0] in "\"'":
            value = value[1:-1]
        values[key.strip()] = value
    for key, value in os.environ.items():
        if key.startswith(("SUPABASE_DB_", "R2_")) or key == "NOVA_APPROVED_R2_DB_IMAGE_UPDATE":
            values[key] = value
    return values


def connection(values: dict[str, str]) -> tuple[list[str], dict[str, str]]:
    raw = values.get("SUPABASE_DB_URL", "")
    username = values.get("SUPABASE_DB_USERNAME", "")
    password = values.get("SUPABASE_DB_PASSWORD", "")
    parsed = urlparse(raw.removeprefix("jdbc:"))
    sslmode = parse_qs(parsed.query).get("sslmode", [""])[0]
    if parsed.scheme != "postgresql" or not parsed.hostname or not username or not password:
        raise RuntimeError("Private Supabase JDBC URL, username, and password are required")
    if sslmode not in {"require", "verify-full"}:
        raise RuntimeError("Supabase JDBC URL must require TLS")
    if parsed.hostname in {"localhost", "127.0.0.1", "::1"}:
        raise RuntimeError("This updater only accepts the configured remote Supabase database")
    command = ["psql", "-X", "-w", "-q", "-A", "-t", "--host", parsed.hostname,
               "--port", str(parsed.port or 5432), "--dbname", parsed.path.lstrip("/").split("?", 1)[0],
               "--username", username, "-v", "ON_ERROR_STOP=1"]
    child_env = os.environ.copy()
    child_env.update({"PGPASSWORD": password, "PGSSLMODE": sslmode})
    if "sslrootcert" in parse_qs(parsed.query):
        child_env["PGSSLROOTCERT"] = parse_qs(parsed.query)["sslrootcert"][0]
    return command, child_env


def psql(command: list[str], child_env: dict[str, str], sql: str) -> str:
    result = subprocess.run(command + ["-c", sql], cwd=ROOT, env=child_env,
                            text=True, capture_output=True, timeout=45)
    if result.returncode:
        # Avoid forwarding connection details or server text into application logs.
        raise RuntimeError("Supabase PostgreSQL command failed; no update was committed")
    return result.stdout.strip()


def sql_string(value: str) -> str:
    return "'" + value.replace("'", "''") + "'"


def write_csv(path: Path, headers: list[str], rows: list[dict[str, str]]) -> None:
    path.parent.mkdir(parents=True, exist_ok=True, mode=0o700)
    with path.open("w", newline="", encoding="utf-8") as stream:
        writer = csv.DictWriter(stream, fieldnames=headers)
        writer.writeheader()
        writer.writerows(rows)
    os.chmod(path, 0o600)


def write_backup_checksums(directory: Path) -> None:
    entries = []
    for path in sorted(directory.iterdir()):
        if path.is_file() and path.name != "SHA256SUMS":
            digest = hashlib.sha256(path.read_bytes()).hexdigest()
            entries.append(f"{digest}  {path.name}")
    checksums = directory / "SHA256SUMS"
    checksums.write_text("\n".join(entries) + "\n", encoding="utf-8")
    os.chmod(checksums, 0o600)


def export_current(command: list[str], child_env: dict[str, str], backup: Path) -> list[dict[str, str]]:
    query = f"COPY (SELECT {PRODUCT_COLUMNS} FROM public.products WHERE image_url LIKE '/assets/%' ORDER BY id) TO STDOUT WITH CSV HEADER"
    output = subprocess.run(command + ["-c", query], cwd=ROOT, env=child_env,
                            text=True, capture_output=True, timeout=45)
    if output.returncode:
        raise RuntimeError("Could not create the read-only Supabase image-reference backup")
    backup.parent.mkdir(parents=True, exist_ok=True, mode=0o700)
    backup.write_text(output.stdout, encoding="utf-8")
    os.chmod(backup, 0o600)
    with backup.open(newline="", encoding="utf-8") as stream:
        return list(csv.DictReader(stream))


def verified_mappings(base_url: str) -> dict[str, str]:
    if not ASSET_MAP.exists() or not MANIFEST.exists():
        return {}
    asset_map = json.loads(ASSET_MAP.read_text(encoding="utf-8"))
    verified = {}
    with MANIFEST.open(newline="", encoding="utf-8") as stream:
        for row in csv.DictReader(stream):
            if row.get("status") in {"uploaded-verified", "already-present-verified", "duplicate-reference-verified"}:
                relative = row["relative_path"]
                key = asset_map.get(relative)
                if key and key == row.get("r2_object_key"):
                    url_key = "/".join(quote(part, safe="-_.~") for part in key.split("/"))
                    verified["/assets/" + relative] = base_url.rstrip("/") + "/" + url_key
    return verified


def transactional_update(command: list[str], child_env: dict[str, str], rows: list[dict[str, str]], rollback: bool) -> None:
    values = []
    for row in rows:
        if not row["id"].isdigit():
            raise RuntimeError("A product identifier in the rollback map is invalid")
        source = row["new_image_url"] if rollback else row["old_image_url"]
        target = row["old_image_url"] if rollback else row["new_image_url"]
        source_key = row.get("new_image_public_id" if rollback else "old_image_public_id") or ""
        target_key = row.get("old_image_public_id" if rollback else "new_image_public_id") or ""
        values.append(f"({int(row['id'])},{sql_string(source)},{sql_string(target)},"
                      f"{sql_string(source_key)},{sql_string(target_key)})")
    expected = len(rows)
    sql = f"""BEGIN;
CREATE TEMP TABLE r2_product_image_ref_map (product_id bigint PRIMARY KEY, source_url text NOT NULL, target_url text NOT NULL, source_public_id text NOT NULL, target_public_id text NOT NULL) ON COMMIT DROP;
INSERT INTO r2_product_image_ref_map VALUES {','.join(values)};
DO $r2_update$
DECLARE expected_rows bigint; changed_rows bigint;
BEGIN
  SELECT count(*) INTO expected_rows FROM r2_product_image_ref_map;
  UPDATE public.products AS p SET image_url = m.target_url, image_public_id = NULLIF(m.target_public_id, '')
    FROM r2_product_image_ref_map AS m
    WHERE p.id = m.product_id AND p.image_url = m.source_url
      AND coalesce(p.image_public_id, '') = m.source_public_id;
  GET DIAGNOSTICS changed_rows = ROW_COUNT;
  IF changed_rows <> expected_rows THEN
    RAISE EXCEPTION 'image reference concurrency check failed';
  END IF;
END
$r2_update$;
COMMIT;"""
    psql(command, child_env, sql)
    if expected < 1:
        raise RuntimeError("No product image references were supplied")


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    action = parser.add_mutually_exclusive_group()
    action.add_argument("--apply", action="store_true", help="apply the verified mapping in one database transaction")
    action.add_argument("--rollback", type=Path, help="restore old image URLs from a generated rollback CSV")
    args = parser.parse_args()
    try:
        values = env_values()
        command, child_env = connection(values)
        conninfo = psql(command, child_env, "\\conninfo")
        if "SSL connection" not in conninfo:
            raise RuntimeError("Supabase connection did not negotiate TLS; stopped before updating")
        print("Supabase session-pooler TLS: verified.")

        stamp = datetime.now().astimezone().strftime("%Y%m%dT%H%M%S%f%z")
        backup_dir = BACKUPS / f"R2-db-images-{stamp}"
        snapshot = backup_dir / "supabase-product-image-references.csv"
        current = export_current(command, child_env, snapshot)
        write_backup_checksums(backup_dir)
        print(f"Fresh local rollback snapshot: {snapshot.relative_to(ROOT)} ({len(current)} product rows).")

        if args.rollback:
            with args.rollback.open(newline="", encoding="utf-8") as stream:
                rollback_rows = list(csv.DictReader(stream))
            if not rollback_rows:
                raise RuntimeError("Rollback CSV contains no product rows")
            transactional_update(command, child_env, rollback_rows, rollback=True)
            print(f"Transactionally restored {len(rollback_rows)} product image URLs and storage keys from the rollback map.")
            return 0

        base_url = values.get("R2_PUBLIC_BASE_URL") or values.get("R2_PUBLIC_URL", "")
        if not base_url.startswith("https://"):
            raise RuntimeError("A verified HTTPS R2 public base URL is required")
        mapping = verified_mappings(base_url)
        asset_map = json.loads(ASSET_MAP.read_text(encoding="utf-8")) if ASSET_MAP.exists() else {}
        updates = []
        missing = 0
        for row in current:
            old_url = row.get("image_url", "")
            new_url = mapping.get(old_url)
            if not new_url:
                missing += 1
                continue
            object_key = asset_map.get(old_url.removeprefix("/assets/"), "")
            if not object_key:
                missing += 1
                continue
            updates.append({"id": row["id"], "slug": row["slug"],
                            "old_image_url": old_url, "new_image_url": new_url,
                            "old_image_public_id": row.get("image_public_id", "") or "",
                            "new_image_public_id": object_key})
        rollback_map = backup_dir / "product-image-url-rollback.csv"
        write_csv(rollback_map, ["id", "slug", "old_image_url", "new_image_url",
                                 "old_image_public_id", "new_image_public_id"], updates)
        write_backup_checksums(backup_dir)
        print(f"Dry run: {len(current)} local product references; {len(updates)} mapped to verified R2 objects; {missing} not mapped.")
        print(f"Rollback mapping: {rollback_map.relative_to(ROOT)}")
        if args.apply:
            if values.get("NOVA_APPROVED_R2_DB_IMAGE_UPDATE", "false").lower() != "true":
                raise RuntimeError("Database update gate is closed; set NOVA_APPROVED_R2_DB_IMAGE_UPDATE=true for this invocation")
            if missing:
                raise RuntimeError("Not all current product image references have verified R2 objects; no update performed")
            transactional_update(command, child_env, updates, rollback=False)
            remaining = int(psql(command, child_env,
                                 "SELECT count(*) FROM public.products WHERE image_url LIKE '/assets/%'"))
            if remaining:
                raise RuntimeError("Post-update verification found remaining local product image references")
            print(f"Supabase image URL update: PASS; {len(updates)} rows committed; local image URL count is zero.")
        return 0
    except Exception as error:
        print(f"Image-reference operation stopped safely: {error}", file=sys.stderr)
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
