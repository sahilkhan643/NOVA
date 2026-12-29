#!/usr/bin/env bash
set -Eeuo pipefail
umask 077

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"
for tool in pg_dump pg_restore psql python3 tar; do
  command -v "$tool" >/dev/null || { echo "Missing required command: $tool" >&2; exit 1; }
done
set -a
[[ ! -f "$ROOT/.env.example" ]] || source "$ROOT/.env.example"
[[ ! -f "$ROOT/.env" ]] || source "$ROOT/.env"
set +a

DB_URL="${DB_URL:-${DATABASE_URL:-jdbc:postgresql://127.0.0.1:5432/${POSTGRES_DB:-nova}}}"
DB_USERNAME="${DB_USERNAME:-${DATABASE_USERNAME:-${POSTGRES_USER:-nova_app}}}"
DB_PASSWORD="${DB_PASSWORD:-${DATABASE_PASSWORD:-${POSTGRES_PASSWORD:-}}}"
if [[ "${NOVA_DB_MODE:-local}" != "local" ]]; then
  echo "This backup utility only reads the local source database." >&2
  exit 1
fi
if [[ -z "$DB_PASSWORD" ]]; then
  echo "Set the database password in the private environment before backing up." >&2
  exit 1
fi
DB_PARTS="$(python3 - "$DB_URL" <<'PY'
from urllib.parse import urlparse, parse_qs, unquote
import sys
value = sys.argv[1]
if value.startswith("jdbc:"):
    value = value[5:]
url = urlparse(value)
if url.scheme not in ("postgres", "postgresql") or not url.hostname:
    raise SystemExit("DB_URL must be a PostgreSQL JDBC/URL value")
db = unquote(url.path.lstrip("/"))
if not db:
    raise SystemExit("DB_URL must include a database name")
query = parse_qs(url.query)
print(url.hostname)
print(url.port or 5432)
print(db)
print(query.get("sslmode", [""])[0])
PY
)"
PGHOST="$(printf '%s\n' "$DB_PARTS" | sed -n '1p')"
PGPORT="$(printf '%s\n' "$DB_PARTS" | sed -n '2p')"
PGDATABASE="$(printf '%s\n' "$DB_PARTS" | sed -n '3p')"
PGSSLMODE="$(printf '%s\n' "$DB_PARTS" | sed -n '4p')"
if [[ "$PGHOST" != "localhost" && "$PGHOST" != "127.0.0.1" && "$PGHOST" != "::1" ]]; then
  echo "Refusing remote host '$PGHOST'; this utility is for a local PostgreSQL backup." >&2
  exit 1
fi
PGUSER="$DB_USERNAME"
PGPASSWORD="$DB_PASSWORD"
export PGHOST PGPORT PGDATABASE PGUSER PGPASSWORD
if [[ -n "$PGSSLMODE" ]]; then export PGSSLMODE; else unset PGSSLMODE; fi

STAMP="$(date '+%Y%m%dT%H%M%S%z')"
BACKUP_ROOT="${NOVA_BACKUP_ROOT:-$HOME/Backups/nova}"
if python3 - "$ROOT" "$BACKUP_ROOT" <<'PY'
from pathlib import Path
import sys
repo, backup = map(lambda value: Path(value).resolve(), sys.argv[1:])
try:
    backup.relative_to(repo)
except ValueError:
    raise SystemExit(0)
raise SystemExit(1)
PY
then :; else
  echo "Backup destination must be outside the Git repository." >&2
  exit 1
fi
DEST="$BACKUP_ROOT/$STAMP"
mkdir -p "$BACKUP_ROOT"
mkdir -m 700 "$DEST"
mkdir "$DEST/database" "$DEST/media"

echo "Creating PostgreSQL custom-format backup at $DEST"
pg_dump --format=custom --file="$DEST/database/nova.dump" "$PGDATABASE"
pg_dump --schema-only --file="$DEST/database/nova_schema.sql" "$PGDATABASE"
pg_restore --list "$DEST/database/nova.dump" >"$DEST/database/pg_restore_toc.txt"

psql -X -v ON_ERROR_STOP=1 -At -c \
  "SELECT format('%I.%I', schemaname, tablename) FROM pg_tables WHERE schemaname='public' ORDER BY tablename" \
  >"$DEST/database/public_relations.txt"
{
  echo 'table,rows'
  while IFS= read -r relation; do
    [[ -n "$relation" ]] || continue
    rows="$(psql -X -v ON_ERROR_STOP=1 -At -c "SELECT count(*) FROM $relation")"
    printf '"%s",%s\n' "$relation" "$rows"
  done <"$DEST/database/public_relations.txt"
} >"$DEST/database/table_record_counts.csv"
psql -X -q -v ON_ERROR_STOP=1 -c \
  "COPY (SELECT installed_rank, version, description, type, script, checksum, installed_on, success FROM public.flyway_schema_history ORDER BY installed_rank) TO STDOUT WITH CSV HEADER" \
  >"$DEST/database/flyway_schema_history.csv"
LATEST="$(psql -X -v ON_ERROR_STOP=1 -At -c \
  "SELECT COALESCE(version, '(baseline)') FROM public.flyway_schema_history WHERE success ORDER BY installed_rank DESC LIMIT 1")"
DB_VERSION="$(psql -X -v ON_ERROR_STOP=1 -At -c 'SELECT version()')"
DB_SIZE="$(psql -X -v ON_ERROR_STOP=1 -At -c "SELECT pg_database_size(current_database())")"
TABLES="$(wc -l <"$DEST/database/public_relations.txt" | tr -d ' ')"
cat >"$DEST/database/database_inventory.txt" <<EOF
NOVA database inventory
Captured: $STAMP
Database: $PGDATABASE
Database version: $DB_VERSION
Database size bytes: $DB_SIZE
Public tables: $TABLES
Latest successful Flyway version by installed_rank: $LATEST
EOF

python3 "$ROOT/scripts/create_media_manifest.py" "$ROOT/frontend/src/assets" "$DEST/media/media_manifest.csv"
tar -czf "$DEST/media/frontend-src-assets.tar.gz" -C "$ROOT/frontend/src" assets
cat >"$DEST/VERIFICATION_REPORT.txt" <<EOF
NOVA backup verification report
Backup location: $DEST
Database: PostgreSQL database '$PGDATABASE'
Custom-format dump: created; pg_restore TOC readable.
Schema-only SQL: created.
Flyway history and public table row counts: exported.
Local frontend assets: archived with a SHA-256 manifest.
Original database was read only during backup.
No cloud upload or primary database switch was performed.
EOF

python3 - "$DEST" <<'PY'
from pathlib import Path
import hashlib, sys
root = Path(sys.argv[1])
entries = []
for path in sorted(p for p in root.rglob("*") if p.is_file() and p.name != "SHA256SUMS.txt"):
    entries.append(f"{hashlib.sha256(path.read_bytes()).hexdigest()}  {path.relative_to(root).as_posix()}")
(root / "SHA256SUMS.txt").write_text("\n".join(entries) + "\n", encoding="utf-8")
for line in (root / "SHA256SUMS.txt").read_text(encoding="utf-8").splitlines():
    digest, relative = line.split("  ", 1)
    if hashlib.sha256((root / relative).read_bytes()).hexdigest() != digest:
        raise SystemExit(f"checksum failed: {relative}")
PY

echo "Backup complete and artifact checksums verified: $DEST"
echo "To perform an isolated test restore later, run scripts/verify_backup_restore.sh '$DEST' --confirm-create-drop-temporary-database"
