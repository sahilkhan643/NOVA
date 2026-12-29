#!/usr/bin/env bash
# Start an independent, disposable Phase 1 preview. Existing services are never stopped.
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
for tool in pg_dump pg_restore initdb pg_ctl createdb psql lsof openssl rsync mvn node python3; do
  command -v "$tool" >/dev/null || { echo "Missing $tool" >&2; exit 2; }
done
for port in 4203 8083 8003 55433; do
  if lsof -nP -iTCP:"$port" -sTCP:LISTEN -t >/dev/null 2>&1; then
    echo "Preview port $port is already in use. No services were changed." >&2; exit 2
  fi
done
umask 077
WORK="$(mktemp -d /private/tmp/nova-assistant-preview.XXXXXX)"
chmod 700 "$WORK"
PIDS=()
PG_STARTED=false
cleanup() {
  for pid in "${PIDS[@]}"; do kill "$pid" 2>/dev/null || true; done
  if [[ "$PG_STARTED" == true ]]; then pg_ctl -D "$WORK/pgdata" -m fast -w stop >/dev/null 2>&1 || true; fi
  echo "Preview stopped. Private runtime and snapshot retained at $WORK"
}
trap cleanup EXIT
trap 'exit 130' INT TERM
mkdir -p "$WORK"/{backend,frontend,ai-service}
rsync -a "$ROOT/backend/src" "$ROOT/backend/pom.xml" "$WORK/backend/"
rsync -a "$ROOT/frontend/src" "$ROOT/frontend/angular.json" "$ROOT/frontend/tsconfig.json" "$ROOT/frontend/tsconfig.app.json" "$ROOT/frontend/package.json" "$WORK/frontend/"
rsync -a "$ROOT/ai-service/app" "$WORK/ai-service/"
ln -s "$ROOT/frontend/node_modules" "$WORK/frontend/node_modules"
# Read the existing preview only. PostgreSQL enforces read-only transactions for pg_dump.
PGOPTIONS='-c default_transaction_read_only=on' PGCONNECT_TIMEOUT=5 pg_dump \
  -h 127.0.0.1 -p 55432 -U "$(id -un)" -d nova_preview -Fc --no-owner --no-acl -f "$WORK/source.dump"
shasum -a 256 "$WORK/source.dump" > "$WORK/source.dump.sha256"
shasum -a 256 -c "$WORK/source.dump.sha256" >/dev/null
DB_PASS="$(openssl rand -hex 32)"
printf '%s\n' "$DB_PASS" > "$WORK/pg-password"
initdb -D "$WORK/pgdata" -U "$(id -un)" --auth-local=trust --auth-host=scram-sha-256 --pwfile="$WORK/pg-password" --no-instructions > "$WORK/initdb.log" 2>&1
pg_ctl -D "$WORK/pgdata" -l "$WORK/postgres.log" -o "-h 127.0.0.1 -p 55433 -k $WORK" -w start >/dev/null
PG_STARTED=true
export PGPASSWORD="$DB_PASS"
createdb -h 127.0.0.1 -p 55433 -U "$(id -un)" nova_assistant_preview
pg_restore -h 127.0.0.1 -p 55433 -U "$(id -un)" -d nova_assistant_preview \
  --single-transaction --no-owner --no-acl --exit-on-error "$WORK/source.dump" > "$WORK/restore.log" 2>&1
unset PGPASSWORD
(cd "$WORK/backend" && LC_ALL=C mvn -o -B -DskipTests package > "$WORK/build-backend.log" 2>&1)
(cd "$WORK/frontend" && LC_ALL=C node node_modules/@angular/cli/bin/ng.js build --output-path "$WORK/frontend-dist" \
  --define 'NOVA_API_ROOT="http://127.0.0.1:8083/api/v1"' --define 'NOVA_R2_ASSET_MAP={}' \
  --define 'NOVA_R2_PUBLIC_BASE_URL=""' > "$WORK/build-frontend.log" 2>&1)
TOKEN="$(openssl rand -hex 32)"
JWT="$(openssl rand -hex 48)"
mkdir -p "$WORK/backend-run"
cd "$WORK/backend-run"
env -i PATH="$PATH" HOME="$WORK" JAVA_HOME="${JAVA_HOME:-}" SPRING_PROFILES_ACTIVE=local,assistant-preview \
  DB_URL=jdbc:postgresql://127.0.0.1:55433/nova_assistant_preview DB_USERNAME="$(id -un)" DB_PASSWORD="$DB_PASS" \
  NOVA_DB_MODE=local NOVA_FLYWAY_ENABLED=true NOVA_ASSISTANT_ENABLED=true NOVA_ASSISTANT_ISOLATED=true \
  NOVA_AI_INTERNAL_TOKEN="$TOKEN" JWT_SECRET="$JWT" SERVER_PORT=8083 SERVER_ADDRESS=127.0.0.1 \
  FRONTEND_ORIGIN=http://127.0.0.1:4203 AI_SERVICE_BASE_URL=http://127.0.0.1:8003 \
  NOVA_REDIS_CACHE_ENABLED=false NOVA_REDIS_RATE_LIMITS_ENABLED=false NOVA_EMAIL_ENABLED=false \
  NOVA_IMAGES_READ_ONLY=true NOVA_IMAGE_STORAGE=r2 \
  python3 "$ROOT/scripts/assistant_preview_backend.py" "$ROOT/.env" "$WORK/backend/target/nova-api-0.1.0-SNAPSHOT.jar" \
  > "$WORK/backend.log" 2>&1 &
PIDS+=($!)
env -i PATH="$PATH" HOME="$WORK" NOVA_AI_PROVIDER=deterministic NOVA_AI_INTERNAL_AUTH_REQUIRED=true NOVA_AI_INTERNAL_TOKEN="$TOKEN" \
  "$ROOT/ai-service/.venv/bin/python" -m uvicorn app.main:app --app-dir "$WORK/ai-service" --host 127.0.0.1 --port 8003 > "$WORK/ai.log" 2>&1 &
PIDS+=($!)
node "$ROOT/frontend/node_modules/vite/bin/vite.js" preview --outDir "$WORK/frontend-dist/browser" --host 127.0.0.1 --port 4203 --strictPort > "$WORK/frontend.log" 2>&1 &
PIDS+=($!)
for i in {1..90}; do
  if curl -fsS http://127.0.0.1:8083/api/v1/health >/dev/null 2>&1 && curl -fsS http://127.0.0.1:8003/api/v1/health >/dev/null 2>&1 && curl -fsS http://127.0.0.1:4203/ >/dev/null 2>&1; then
    echo "Phase 1 preview ready at http://127.0.0.1:4203/ (private runtime: $WORK)"
    wait
    exit 0
  fi
  sleep 1
done
echo "Preview startup failed. Inspect private logs under $WORK" >&2
exit 1
