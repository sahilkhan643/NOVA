#!/usr/bin/env bash
set -Eeuo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$ROOT"

for tool in java mvn node npm python3 curl; do
  if ! command -v "$tool" >/dev/null 2>&1; then
    echo "Missing required command: $tool" >&2
    exit 1
  fi
done

# Load documented defaults first, then let the private .env override them.
set -a
if [[ -f "$ROOT/.env.example" ]]; then source "$ROOT/.env.example"; fi
if [[ -f "$ROOT/.env" ]]; then source "$ROOT/.env"; fi
set +a

# Optional local launch controls, applied after loading the private environment.
if [[ "${NOVA_LAUNCH_LOCAL_DATABASE:-false}" == "true" ]]; then
  export NOVA_DB_MODE=local SPRING_PROFILES_ACTIVE=local
  export DB_URL="jdbc:postgresql://127.0.0.1:5432/nova" DB_USERNAME="$(id -un)" DB_PASSWORD=""
fi
if [[ "${NOVA_LAUNCH_SKIP_MIGRATIONS:-false}" == "true" ]]; then
  export NOVA_FLYWAY_ENABLED=false SPRING_FLYWAY_ENABLED=false
fi
if [[ "${NOVA_LAUNCH_EPHEMERAL_JWT:-false}" == "true" && -z "${JWT_SECRET:-}" ]]; then
  command -v openssl >/dev/null 2>&1 || { echo "OpenSSL is required for a temporary signing key." >&2; exit 1; }
  export JWT_SECRET="$(openssl rand -hex 48)"
fi

POSTGRES_DB="${POSTGRES_DB:-nova}"
POSTGRES_USER="${POSTGRES_USER:-nova_app}"
POSTGRES_PASSWORD="${POSTGRES_PASSWORD:-change_me_locally}"
DATABASE_USERNAME="${DATABASE_USERNAME:-$POSTGRES_USER}"
DATABASE_PASSWORD="${DATABASE_PASSWORD:-$POSTGRES_PASSWORD}"
DATABASE_URL="${DB_URL:-${DATABASE_URL:-jdbc:postgresql://127.0.0.1:5432/$POSTGRES_DB}}"
DATABASE_USERNAME="${DB_USERNAME:-$DATABASE_USERNAME}"
DATABASE_PASSWORD="${DB_PASSWORD:-$DATABASE_PASSWORD}"
NOVA_DB_MODE="${NOVA_DB_MODE:-local}"
if [[ "$NOVA_DB_MODE" != "local" && "$NOVA_DB_MODE" != "cloud" ]]; then
  echo "NOVA_DB_MODE must be 'local' or 'cloud'." >&2
  exit 1
fi
if [[ "$NOVA_DB_MODE" == "cloud" ]]; then
  DB_URL="${DB_URL:-${SUPABASE_DB_URL:-}}"
  DB_USERNAME="${DB_USERNAME:-${SUPABASE_DB_USERNAME:-}}"
  DB_PASSWORD="${DB_PASSWORD:-${SUPABASE_DB_PASSWORD:-}}"
  DATABASE_URL="${DB_URL:-$DATABASE_URL}"
  DATABASE_USERNAME="${DB_USERNAME:-$DATABASE_USERNAME}"
  DATABASE_PASSWORD="${DB_PASSWORD:-$DATABASE_PASSWORD}"
fi
if [[ "$NOVA_DB_MODE" == "local" ]]; then
  DB_URL="${DB_URL:-$DATABASE_URL}"
  DB_USERNAME="${DB_USERNAME:-$DATABASE_USERNAME}"
  DB_PASSWORD="${DB_PASSWORD-$DATABASE_PASSWORD}"
  DATABASE_URL="$DB_URL"
  DATABASE_USERNAME="$DB_USERNAME"
  DATABASE_PASSWORD="$DB_PASSWORD"
  for tool in pg_isready psql; do
    if ! command -v "$tool" >/dev/null 2>&1; then
      echo "Missing required local PostgreSQL command: $tool" >&2
      exit 1
    fi
  done
  if [[ -z "${SPRING_PROFILES_ACTIVE:-}" ]]; then
    export SPRING_PROFILES_ACTIVE=local
  fi
elif [[ -z "${SPRING_PROFILES_ACTIVE:-}" ]]; then
  export SPRING_PROFILES_ACTIVE=cloud
fi

DB_AUTHORITY="${DATABASE_URL#jdbc:postgresql://}"
DB_AUTHORITY="${DB_AUTHORITY%%/*}"
DB_AUTHORITY="${DB_AUTHORITY%%\?*}"
if [[ "$DB_AUTHORITY" == *:* ]]; then
  DB_HOST="${DB_AUTHORITY%%:*}"
  DB_PORT="${DB_AUTHORITY##*:}"
else
  DB_HOST="$DB_AUTHORITY"
  DB_PORT=5432
fi
if [[ "$DB_HOST" == \[*\] ]]; then DB_HOST="${DB_HOST#\[}"; DB_HOST="${DB_HOST%\]}"; fi
DB_PATH="${DATABASE_URL#jdbc:postgresql://}"
DB_PATH="${DB_PATH#*/}"
DB_NAME="${DATABASE_NAME:-${DB_PATH%%\?*}}"
DB_NAME="${DB_NAME:-$POSTGRES_DB}"

if [[ "$NOVA_DB_MODE" == "cloud" ]]; then
  if [[ "${NOVA_CLOUD_SWITCH_APPROVED:-false}" != "true" ]]; then
    echo "Cloud mode is gated. Set NOVA_CLOUD_SWITCH_APPROVED=true only after reviewing the migration report." >&2
    exit 1
  fi
  if [[ "$DB_HOST" == "localhost" || "$DB_HOST" == "127.0.0.1" || "$DB_HOST" == "::1" ]]; then
    echo "Cloud mode requires a remote PostgreSQL endpoint." >&2
    exit 1
  fi
  if [[ -z "${DB_URL:-}" || -z "${DB_USERNAME:-}" || -z "${DB_PASSWORD:-}" ]]; then
    echo "Cloud mode requires DB_URL, DB_USERNAME, and DB_PASSWORD in the private environment." >&2
    exit 1
  fi
  if [[ "$DATABASE_URL" != *"sslmode=require"* && "$DATABASE_URL" != *"sslmode=verify-full"* ]]; then
    echo "Cloud PostgreSQL must use TLS: include sslmode=require or sslmode=verify-full in DB_URL." >&2
    exit 1
  fi
  if [[ "${NOVA_FLYWAY_ENABLED:-true}" == "true" && "${NOVA_CLOUD_FLYWAY_APPROVED:-false}" != "true" ]]; then
    echo "Cloud Flyway is gated. Review the schema dry-run, then set NOVA_CLOUD_FLYWAY_APPROVED=true explicitly." >&2
    exit 1
  fi
elif [[ "$DB_HOST" != "localhost" && "$DB_HOST" != "127.0.0.1" && "$DB_HOST" != "::1" ]]; then
  echo "Remote PostgreSQL URL detected. Set NOVA_DB_MODE=cloud and review its approval gates first." >&2
  exit 1
fi

# These are computed after loading .env, so export them explicitly to Maven/Spring.
# The cloud profile can then resolve the same private credentials used by the launcher.
export DB_URL DB_USERNAME DB_PASSWORD DATABASE_URL DATABASE_USERNAME DATABASE_PASSWORD

DB_STARTED_LOCAL=0
DB_STARTED_DOCKER=0
API_PID=""
AI_PID=""
FRONTEND_PID=""
CLEANED=0

stop_tree() {
  local pid="$1" child
  for child in $(pgrep -P "$pid" 2>/dev/null || true); do
    stop_tree "$child"
  done
  kill -TERM "$pid" 2>/dev/null || true
}

cleanup() {
  [[ "$CLEANED" == 1 ]] && return
  CLEANED=1
  trap - EXIT INT TERM
  for pid in "$FRONTEND_PID" "$AI_PID" "$API_PID"; do
    [[ -n "$pid" ]] && stop_tree "$pid"
  done
  for pid in "$FRONTEND_PID" "$AI_PID" "$API_PID"; do
    [[ -n "$pid" ]] && wait "$pid" 2>/dev/null || true
  done
  if [[ "$DB_STARTED_LOCAL" == 1 ]]; then
    "$PG_CTL" -D "$PGDATA" stop -m fast >/dev/null 2>&1 || true
  fi
  if [[ "$DB_STARTED_DOCKER" == 1 ]]; then
    docker compose stop postgres >/dev/null 2>&1 || true
  fi
}

trap cleanup EXIT
trap 'exit 130' INT
trap 'exit 143' TERM

port_is_busy() {
  if command -v lsof >/dev/null 2>&1; then
    lsof -nP -iTCP:"$1" -sTCP:LISTEN -t >/dev/null 2>&1
  else
    python3 - "$1" <<'PY'
import socket, sys
s = socket.socket()
s.settimeout(0.25)
try:
    sys.exit(0 if s.connect_ex(("127.0.0.1", int(sys.argv[1]))) == 0 else 1)
finally:
    s.close()
PY
  fi
}

choose_port() {
  local env_name="$1" port="$2"
  local override="${!env_name:-}"
  if [[ -n "$override" ]]; then
    if port_is_busy "$override"; then
      echo "Requested $env_name port $override is already in use." >&2
      return 1
    fi
    echo "$override"
    return 0
  fi
  while port_is_busy "$port"; do port=$((port + 1)); done
  echo "$port"
}

wait_for_database() {
  local attempt
  for attempt in {1..40}; do
    if pg_isready -h "$DB_HOST" -p "$DB_PORT" -U "$DATABASE_USERNAME" -d "$DB_NAME" >/dev/null 2>&1; then
      return 0
    fi
    sleep 1
  done
  return 1
}

if [[ "$NOVA_DB_MODE" == "local" ]]; then
if ! pg_isready -h "$DB_HOST" -p "$DB_PORT" -U "$DATABASE_USERNAME" -d "$DB_NAME" >/dev/null 2>&1; then
  if [[ "$DB_HOST" != "localhost" && "$DB_HOST" != "127.0.0.1" && "$DB_HOST" != "::1" ]]; then
    echo "PostgreSQL at $DB_HOST:$DB_PORT is not accepting connections." >&2
    exit 1
  fi

  if command -v pg_ctl >/dev/null 2>&1; then
    PG_CTL="$(command -v pg_ctl)"
    if [[ -z "${PGDATA:-}" ]]; then
      if command -v brew >/dev/null 2>&1; then
        BREW_PREFIX="$(brew --prefix 2>/dev/null || true)"
        PGDATA="$BREW_PREFIX/var/postgresql@16"
      else
        PGDATA=""
      fi
    fi
    if [[ -z "$PGDATA" ]]; then
      echo "Set PGDATA to your PostgreSQL 16 data directory." >&2
      exit 1
    fi
    mkdir -p "$ROOT/.nova-runtime"
    if [[ ! -f "$PGDATA/PG_VERSION" ]]; then
      if ! command -v initdb >/dev/null 2>&1; then
        echo "PostgreSQL data is not initialized. Install PostgreSQL 16 or Docker Compose." >&2
        exit 1
      fi
      mkdir -p "$PGDATA"
      PGPASS_FILE="$ROOT/.nova-runtime/postgres-password"
      (umask 077; printf '%s\n' "$POSTGRES_PASSWORD" > "$PGPASS_FILE")
      initdb -D "$PGDATA" --username="$POSTGRES_USER" --pwfile="$PGPASS_FILE" \
        --auth-local=trust --auth-host=scram-sha-256
      rm -f "$PGPASS_FILE"
      PG_INITIALIZED=1
    else
      PG_INITIALIZED=0
    fi
    "$PG_CTL" -D "$PGDATA" -l "$ROOT/.nova-runtime/postgres.log" \
      -o "-h 127.0.0.1 -p $DB_PORT" start
    DB_STARTED_LOCAL=1
    if [[ "$PG_INITIALIZED" == 1 ]]; then
      PGPASSWORD="$POSTGRES_PASSWORD" createdb -h 127.0.0.1 -p "$DB_PORT" \
        -U "$POSTGRES_USER" "$POSTGRES_DB"
    fi
  elif command -v docker >/dev/null 2>&1 && docker compose version >/dev/null 2>&1 \
      && docker info >/dev/null 2>&1; then
    docker compose up -d postgres
    DB_STARTED_DOCKER=1
  else
    echo "PostgreSQL is down. Install PostgreSQL 16 or start Docker Compose." >&2
    exit 1
  fi
fi

if ! wait_for_database; then
  echo "PostgreSQL did not become ready at $DB_HOST:$DB_PORT." >&2
  exit 1
fi
if ! PGPASSWORD="$DATABASE_PASSWORD" psql -h "$DB_HOST" -p "$DB_PORT" \
    -U "$DATABASE_USERNAME" -d "$DB_NAME" -c 'SELECT 1' >/dev/null 2>&1; then
  echo "Cannot connect to database '$DB_NAME' as '$DATABASE_USERNAME'. Check private database settings." >&2
  exit 1
fi
fi

if [[ ! -x "$ROOT/frontend/node_modules/.bin/ngc" ]]; then
  (cd "$ROOT/frontend" && npm ci)
fi
if [[ ! -x "$ROOT/ai-service/.venv/bin/python" ]]; then
  python3 -m venv "$ROOT/ai-service/.venv"
fi
if ! "$ROOT/ai-service/.venv/bin/python" -c 'import fastapi, uvicorn' >/dev/null 2>&1; then
  "$ROOT/ai-service/.venv/bin/python" -m pip install -r "$ROOT/ai-service/requirements.txt"
fi

API_PORT="$(choose_port NOVA_API_PORT "${SERVER_PORT:-8081}")"
AI_PORT="$(choose_port NOVA_AI_PORT 8001)"
FRONTEND_PORT="$(choose_port NOVA_FRONTEND_PORT 4201)"
export SERVER_PORT="$API_PORT"
export AI_SERVICE_BASE_URL="http://127.0.0.1:$AI_PORT"
export FRONTEND_ORIGIN="http://localhost:$FRONTEND_PORT"
export NOVA_API_ROOT="http://localhost:$API_PORT/api/v1"
export NOVA_FRONTEND_PORT="$FRONTEND_PORT"

echo "Building frontend with API at $NOVA_API_ROOT"
(cd "$ROOT/frontend" && npm run build)

echo "Starting NOVA API, advisor, and frontend..."
(cd "$ROOT/backend" && mvn spring-boot:run) &
API_PID=$!
(cd "$ROOT/ai-service" && .venv/bin/python -m uvicorn app.main:app --host 127.0.0.1 --port "$AI_PORT") &
AI_PID=$!
(cd "$ROOT/frontend" && ./node_modules/.bin/vite preview --outDir dist/browser --host 127.0.0.1 --port "$FRONTEND_PORT" --strictPort) &
FRONTEND_PID=$!

wait_for_url() {
  local name="$1" url="$2" pid="$3" attempt
  for attempt in {1..90}; do
    if curl -fsS --max-time 2 "$url" >/dev/null 2>&1; then return 0; fi
    if ! kill -0 "$pid" 2>/dev/null; then
      echo "$name exited before becoming ready." >&2
      return 1
    fi
    sleep 1
  done
  echo "$name did not respond at $url." >&2
  return 1
}

wait_for_url "API" "http://127.0.0.1:$API_PORT/api/v1/health" "$API_PID"
wait_for_url "AI service" "http://127.0.0.1:$AI_PORT/api/v1/health" "$AI_PID"
wait_for_url "Frontend" "http://127.0.0.1:$FRONTEND_PORT/" "$FRONTEND_PID"
if ! curl -fsS --max-time 5 "$NOVA_API_ROOT/products?size=1" >/dev/null; then
  echo "The public catalogue endpoint is not responding. Check the API log above." >&2
  exit 1
fi

echo
echo "NOVA is ready:"
echo "  UI:       http://localhost:$FRONTEND_PORT"
echo "  API:      http://localhost:$API_PORT/api/v1/health"
echo "  Advisor:  http://localhost:$AI_PORT/docs"
echo "  Database: $DB_HOST:$DB_PORT/$DB_NAME"
echo "Press Ctrl+C to stop the app services."

while true; do
  for pid in "$API_PID" "$AI_PID" "$FRONTEND_PID"; do
    state="$(ps -o stat= -p "$pid" 2>/dev/null || true)"
    if [[ -z "$state" || "$state" == Z* ]]; then
      echo "A NOVA service exited. Stopping the remaining services." >&2
      exit 1
    fi
  done
  sleep 1
done
