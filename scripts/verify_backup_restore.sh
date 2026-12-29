#!/usr/bin/env bash
set -Eeuo pipefail
umask 077

if [[ $# -ne 2 || "$2" != "--confirm-create-drop-temporary-database" ]]; then
  echo "Usage: $0 BACKUP_DIR --confirm-create-drop-temporary-database" >&2
  echo "This creates and drops only a generated temporary database on the local cluster." >&2
  exit 2
fi
BACKUP_DIR="$(cd "$1" && pwd)"
[[ -s "$BACKUP_DIR/database/nova.dump" ]] || { echo "No custom PostgreSQL dump found." >&2; exit 1; }
[[ "${NOVA_DB_MODE:-local}" == "local" ]] || { echo "Restore verification is restricted to local mode." >&2; exit 1; }
for tool in createdb dropdb pg_restore psql; do command -v "$tool" >/dev/null || exit 1; done

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
set -a
[[ ! -f "$ROOT/.env.example" ]] || source "$ROOT/.env.example"
[[ ! -f "$ROOT/.env" ]] || source "$ROOT/.env"
set +a
[[ "${NOVA_DB_MODE:-local}" == "local" ]] || { echo "Restore verification is restricted to local mode." >&2; exit 1; }
python3 - "$BACKUP_DIR" <<'PY'
import hashlib
from pathlib import Path
import sys
root = Path(sys.argv[1])
for line in (root / "SHA256SUMS.txt").read_text(encoding="utf-8").splitlines():
    digest, relative = line.split("  ", 1)
    if hashlib.sha256((root / relative).read_bytes()).hexdigest() != digest:
        raise SystemExit(f"Backup checksum failed: {relative}")
PY
DB_NAME="nova_verify_$(date '+%Y%m%d%H%M%S')_$$_${RANDOM:-0}"
RESTORE_CREATED=0
export PGPASSWORD="${DATABASE_PASSWORD:-${POSTGRES_PASSWORD:-}}"
export PGUSER="${DATABASE_USERNAME:-${POSTGRES_USER:-nova_app}}"
export PGHOST=127.0.0.1
export PGPORT=5432
if [[ -z "$PGPASSWORD" ]]; then echo "Local database password is not configured." >&2; exit 1; fi
cleanup() { [[ "$RESTORE_CREATED" == 1 ]] && dropdb --if-exists --host="$PGHOST" --port="$PGPORT" "$DB_NAME" >/dev/null 2>&1 || true; }
trap cleanup EXIT INT TERM
if [[ "$(psql -X -At -c "SELECT 1 FROM pg_database WHERE datname='$DB_NAME'")" == "1" ]]; then
  echo "Generated verification database name is already in use; refusing to touch it." >&2
  exit 1
fi
createdb --host="$PGHOST" --port="$PGPORT" --template=template0 "$DB_NAME"
RESTORE_CREATED=1
pg_restore --exit-on-error --no-owner --no-acl --dbname="$DB_NAME" "$BACKUP_DIR/database/nova.dump"

python3 - "$BACKUP_DIR/database/table_record_counts.csv" "$DB_NAME" <<'PY'
import csv, os, subprocess, sys
expected = {row["table"].strip('"'): int(row["rows"]) for row in csv.DictReader(open(sys.argv[1], newline="", encoding="utf-8"))}
env = os.environ.copy()
actual = {}
tables = subprocess.check_output(["psql", "-X", "-At", "-d", sys.argv[2], "-c",
    "SELECT format('%I.%I', schemaname, tablename) FROM pg_tables WHERE schemaname='public' ORDER BY tablename"], env=env, text=True).splitlines()
for table in tables:
    count = subprocess.check_output(["psql", "-X", "-At", "-d", sys.argv[2], "-c", f"SELECT count(*) FROM {table}"], env=env, text=True).strip()
    actual[table] = int(count)
if expected != actual:
    print("Isolated restore row counts differ from the backup manifest.", file=sys.stderr)
    print("expected tables:", len(expected), "restored tables:", len(actual), file=sys.stderr)
    raise SystemExit(1)
print(f"Isolated restore verified: {len(actual)} public tables and exact row counts match.")
PY

echo "Temporary verification database will now be dropped: $DB_NAME"
