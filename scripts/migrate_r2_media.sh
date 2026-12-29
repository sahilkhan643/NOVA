#!/usr/bin/env bash
set -Eeuo pipefail
umask 077

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
MODE="dry-run"
if [[ $# -eq 1 && "$1" == "--execute" ]]; then MODE="execute"; fi
if [[ $# -gt 1 || ( $# -eq 1 && "$1" != "--execute" ) ]]; then
  echo "Usage: $0 [--execute]" >&2
  exit 2
fi
command -v python3 >/dev/null || { echo "Missing required command: python3" >&2; exit 1; }
set -a
[[ ! -f "$ROOT/.env.example" ]] || source "$ROOT/.env.example"
[[ ! -f "$ROOT/.env" ]] || source "$ROOT/.env"
set +a

if [[ "$MODE" == "dry-run" ]]; then
  MANIFEST="$(mktemp "${TMPDIR:-/tmp}/nova-media-manifest.XXXXXX.csv")"
  trap 'rm -f "$MANIFEST"' EXIT INT TERM
  python3 "$ROOT/scripts/create_media_manifest.py" "$ROOT/frontend/src/assets" "$MANIFEST"
  echo "DRY RUN: local plan only; no network calls, object writes, or deletions."
  python3 - "$MANIFEST" "${R2_PUBLIC_BUCKET:-quickcommerce-public}" <<'PY'
import csv, sys
for row in csv.DictReader(open(sys.argv[1], newline="", encoding="utf-8")):
    print(f"{row['relative_path']} -> s3://{sys.argv[2]}/nova/assets/{row['relative_path']} ({row['bytes']} bytes, sha256 {row['sha256']})")
PY
  exit 0
fi

for tool in aws; do command -v "$tool" >/dev/null || { echo "Missing required command: $tool" >&2; exit 1; }; done
: "${R2_ENDPOINT:?Set R2_ENDPOINT in the private environment}"
: "${R2_ACCOUNT_ID:?Set R2_ACCOUNT_ID in the private environment}"
: "${R2_ACCESS_KEY_ID:?Set R2_ACCESS_KEY_ID in the private environment}"
: "${R2_SECRET_ACCESS_KEY:?Set R2_SECRET_ACCESS_KEY in the private environment}"
: "${R2_PUBLIC_BUCKET:?Set R2_PUBLIC_BUCKET in the private environment}"
: "${R2_PUBLIC_BASE_URL:?Set R2_PUBLIC_BASE_URL in the private environment}"
if [[ "${NOVA_APPROVED_R2_BULK_UPLOAD:-false}" != "true" ]]; then
  echo "Bulk upload blocked. After reviewing the manifest and explicitly approving the upload, set NOVA_APPROVED_R2_BULK_UPLOAD=true." >&2
  exit 1
fi
export AWS_ACCESS_KEY_ID="$R2_ACCESS_KEY_ID"
export AWS_SECRET_ACCESS_KEY="$R2_SECRET_ACCESS_KEY"
export AWS_DEFAULT_REGION=auto
export AWS_EC2_METADATA_DISABLED=true
aws s3 sync "$ROOT/frontend/src/assets/" "s3://${R2_PUBLIC_BUCKET}/nova/assets/" \
  --endpoint-url "$R2_ENDPOINT" --no-follow-symlinks --no-progress
echo "Upload command completed. Original local files were retained; no delete flag was used."
