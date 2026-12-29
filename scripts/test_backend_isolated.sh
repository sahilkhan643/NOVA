#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
PG_CTL="$(command -v pg_ctl || true)"
INITDB="$(command -v initdb || true)"
CREATEDB="$(command -v createdb || true)"
if [[ -z "$PG_CTL" || -z "$INITDB" || -z "$CREATEDB" ]]; then
  echo "Install PostgreSQL server tools (pg_ctl, initdb, createdb) to run isolated backend tests." >&2
  exit 2
fi

TEST_ROOT="$(mktemp -d "${TMPDIR:-/tmp}/nova-postgres-test.XXXXXX")"
PGDATA="$TEST_ROOT/data"
PGLOG="$TEST_ROOT/postgres.log"
PGUSER="$(id -un)"
PGPORT=$((49152 + RANDOM % 16384))
while lsof -nP -iTCP:"$PGPORT" -sTCP:LISTEN >/dev/null 2>&1; do
  PGPORT=$((49152 + RANDOM % 16384))
done
cleanup() {
  "$PG_CTL" -D "$PGDATA" -m immediate -w stop >/dev/null 2>&1 || true
  rm -rf "$TEST_ROOT"
}
trap cleanup EXIT INT TERM

"$INITDB" -D "$PGDATA" --username="$PGUSER" --auth-local=trust --auth-host=trust --no-instructions >/dev/null
"$PG_CTL" -D "$PGDATA" -l "$PGLOG" -o "-h 127.0.0.1 -p $PGPORT -k $TEST_ROOT" -w start >/dev/null
"$CREATEDB" --host=127.0.0.1 --port="$PGPORT" --username="$PGUSER" nova_test

cd "$ROOT_DIR/backend"
TEST_ARGS=()
if [[ -n "${NOVA_TEST_CLASS:-}" ]]; then
  TEST_ARGS+=("-Dtest=$NOVA_TEST_CLASS")
fi
env -i PATH="$PATH" HOME="$HOME" JAVA_HOME="${JAVA_HOME:-}" \
  SPRING_PROFILES_ACTIVE=local NOVA_ISOLATED_TEST_DATABASE=true NOVA_DB_MODE=local \
  NOVA_FLYWAY_ENABLED=true NOVA_REDIS_CACHE_ENABLED=false NOVA_REDIS_RATE_LIMITS_ENABLED=false \
  NOVA_EMAIL_ENABLED=false DB_URL="jdbc:postgresql://127.0.0.1:$PGPORT/nova_test" \
  DB_USERNAME="$PGUSER" DB_PASSWORD="" \
  NOVA_IMAGE_STORAGE="${NOVA_TEST_IMAGE_STORAGE:-r2}" \
  NOVA_R2_AUDIT_ENABLED="${NOVA_R2_AUDIT_ENABLED:-false}" mvn -B test ${TEST_ARGS[@]+"${TEST_ARGS[@]}"}
