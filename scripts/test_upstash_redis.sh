#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
if [[ ! -f "$ROOT_DIR/.env" ]]; then
  echo "Private .env is required. Set the Upstash REDIS_* values there first." >&2
  exit 2
fi
set -a
source "$ROOT_DIR/.env"
set +a
export NOVA_UPSTASH_TEST_ENABLED=true

cd "$ROOT_DIR/backend"
mvn -B -Dtest=UpstashRedisConnectionTest test
