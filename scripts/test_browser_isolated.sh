#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
for tool in pg_ctl initdb createdb psql lsof mvn node; do
  command -v "$tool" >/dev/null || { echo "Missing $tool" >&2; exit 2; }
done
TMP="$(mktemp -d "${TMPDIR:-/tmp}/nova-browser-test.XXXXXX")"
PGUSER="$(id -un)"
ASSISTANT_ENABLED="${NOVA_TEST_ASSISTANT:-false}"
PROFILES=local
if [[ "$ASSISTANT_ENABLED" == true ]]; then PROFILES=local,assistant-preview; fi
AI_INTERNAL_TOKEN="$(openssl rand -hex 32)"
free_port() {
  local port
  while :; do
    port=$((49152 + RANDOM % 16384))
    if ! lsof -nP -iTCP:"$port" -sTCP:LISTEN >/dev/null 2>&1; then echo "$port"; return; fi
  done
}
PGPORT="$(free_port)"
API_PORT="$(free_port)"
UI_PORT="$(free_port)"
AI_PORT="$(free_port)"
PIDS=()
cleanup() {
  if [[ "${NOVA_E2E_DEBUG:-false}" == "true" ]]; then
    cp "$TMP/backend.log" "${TMPDIR:-/tmp}/nova-isolated-backend-debug.log" 2>/dev/null || true
    cp "$TMP/ai.log" "${TMPDIR:-/tmp}/nova-isolated-ai-debug.log" 2>/dev/null || true
  fi
  for pid in "${PIDS[@]}"; do kill "$pid" 2>/dev/null || true; done
  pg_ctl -D "$TMP/data" -m immediate -w stop >/dev/null 2>&1 || true
  rm -rf "$TMP"
}
trap cleanup EXIT
initdb -D "$TMP/data" --username="$PGUSER" --auth-local=trust --auth-host=trust --no-instructions >/dev/null
pg_ctl -D "$TMP/data" -l "$TMP/postgres.log" -o "-h 127.0.0.1 -p $PGPORT -k $TMP" -w start >/dev/null
createdb -h 127.0.0.1 -p "$PGPORT" -U "$PGUSER" nova_test
cd "$ROOT/backend"
mvn -B -DskipTests package > "$TMP/package.log" 2>&1 || { tail -30 "$TMP/package.log"; exit 1; }
cd "$ROOT/frontend"
node node_modules/@angular/cli/bin/ng.js build --output-path "$TMP/frontend" \
  --define "NOVA_API_ROOT=\"http://127.0.0.1:$API_PORT/api/v1\"" \
  --define 'NOVA_R2_ASSET_MAP={}' --define 'NOVA_R2_PUBLIC_BASE_URL=""' > "$TMP/build.log" 2>&1 || { tail -30 "$TMP/build.log"; exit 1; }
cd "$TMP"
env -i PATH="$PATH" HOME="$TMP" NOVA_DB_MODE=local SPRING_PROFILES_ACTIVE="$PROFILES" \
  NOVA_ISOLATED_TEST_DATABASE=true NOVA_ASSISTANT_ENABLED="$ASSISTANT_ENABLED" \
  NOVA_ASSISTANT_ISOLATED="$ASSISTANT_ENABLED" NOVA_AI_INTERNAL_TOKEN="$AI_INTERNAL_TOKEN" \
  DB_URL="jdbc:postgresql://127.0.0.1:$PGPORT/nova_test" DB_USERNAME="$PGUSER" DB_PASSWORD="" \
  NOVA_FLYWAY_ENABLED=true \
  JWT_SECRET="$(openssl rand -hex 48)" SERVER_PORT="$API_PORT" \
  FRONTEND_ORIGIN="http://127.0.0.1:$UI_PORT" AI_SERVICE_BASE_URL="http://127.0.0.1:$AI_PORT" \
  NOVA_AI_REQUESTS_PER_MINUTE=1000 NOVA_AI_GLOBAL_REQUESTS_PER_MINUTE=10000 \
  NOVA_REDIS_CACHE_ENABLED=false NOVA_REDIS_RATE_LIMITS_ENABLED=false NOVA_EMAIL_ENABLED=false \
  java -jar "$ROOT/backend/target/nova-api-0.1.0-SNAPSHOT.jar" > "$TMP/backend.log" 2>&1 &
PIDS+=($!)
env -i PATH="$PATH" HOME="$TMP" NOVA_AI_PROVIDER=deterministic NOVA_AI_INTERNAL_AUTH_REQUIRED="$ASSISTANT_ENABLED" NOVA_AI_INTERNAL_TOKEN="$AI_INTERNAL_TOKEN" \
  "$ROOT/ai-service/.venv/bin/python" -m uvicorn app.main:app --app-dir "$ROOT/ai-service" --host 127.0.0.1 --port "$AI_PORT" > "$TMP/ai.log" 2>&1 &
PIDS+=($!)
node "$ROOT/frontend/node_modules/vite/bin/vite.js" preview --outDir "$TMP/frontend/browser" --host 127.0.0.1 --port "$UI_PORT" --strictPort > "$TMP/frontend.log" 2>&1 &
PIDS+=($!)
for i in {1..90}; do
  if curl -fsS "http://127.0.0.1:$API_PORT/api/v1/health" >/dev/null 2>&1 && \
     curl -fsS "http://127.0.0.1:$AI_PORT/api/v1/health" >/dev/null 2>&1 && \
     curl -fsS "http://127.0.0.1:$UI_PORT/" >/dev/null 2>&1; then break; fi
  if [[ "$i" == 90 ]]; then echo "Service startup failed"; tail -15 "$TMP/backend.log"; tail -10 "$TMP/ai.log"; exit 1; fi
  sleep 1
done
if [[ "$ASSISTANT_ENABLED" == true ]]; then
  code="$(curl -s -o /dev/null -w '%{http_code}' "http://127.0.0.1:$AI_PORT/api/v1/chat/plan")"
  [[ "$code" == 401 ]] || { echo "Internal AI authentication check failed"; exit 1; }
fi
# Browser wishlist tests need a non-demo product. This database is disposable and loopback-only.
psql -h 127.0.0.1 -p "$PGPORT" -U "$PGUSER" -d nova_test -v ON_ERROR_STOP=1 -c \
  'UPDATE products SET demo_record=false WHERE id IN (SELECT id FROM products WHERE active ORDER BY id LIMIT 48)' >/dev/null
cd "$ROOT/frontend"
export NOVA_ISOLATED_TEST_DATABASE=true NOVA_E2E_API_ROOT="http://127.0.0.1:$API_PORT/api/v1" NOVA_E2E_BASE_URL="http://127.0.0.1:$UI_PORT"
export NOVA_TEST_ASSISTANT="$ASSISTANT_ENABLED"
export NOVA_E2E_PG_PORT="$PGPORT" NOVA_E2E_PG_USER="$PGUSER"
if [[ -z "${NOVA_E2E_BROWSER_EXECUTABLE:-}" && -x "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome" ]]; then
  export NOVA_E2E_BROWSER_EXECUTABLE="/Applications/Google Chrome.app/Contents/MacOS/Google Chrome"
fi
echo "Isolated PostgreSQL, Spring Boot, FastAPI and Angular are ready."
if [[ -n "${NOVA_E2E_GREP:-}" ]]; then
  node node_modules/@playwright/test/cli.js test --grep "$NOVA_E2E_GREP"
else
  node node_modules/@playwright/test/cli.js test
fi

if [[ "${NOVA_E2E_LOAD:-false}" == "true" ]]; then
  export NOVA_E2E_BACKEND_PID="${PIDS[0]}"
  python3 "$ROOT/scripts/load_catalog_local.py"
  psql -h 127.0.0.1 -p "$PGPORT" -U "$PGUSER" -d nova_test -Atc "select count(*) from pg_stat_activity where datname='nova_test'"
fi
