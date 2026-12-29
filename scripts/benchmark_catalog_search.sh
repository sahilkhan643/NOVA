#!/usr/bin/env bash
set -euo pipefail
for tool in pg_ctl initdb psql lsof; do command -v "$tool" >/dev/null; done
TMP="$(mktemp -d "${TMPDIR:-/tmp}/nova-search-bench.XXXXXX")"
PORT=$((49152 + RANDOM % 16384))
while lsof -nP -iTCP:"$PORT" -sTCP:LISTEN >/dev/null 2>&1; do PORT=$((49152 + RANDOM % 16384)); done
cleanup() { pg_ctl -D "$TMP/data" -m immediate -w stop >/dev/null 2>&1 || true; rm -rf "$TMP"; }
trap cleanup EXIT
initdb -D "$TMP/data" --auth-local=trust --auth-host=trust --no-instructions >/dev/null
pg_ctl -D "$TMP/data" -l "$TMP/postgres.log" -o "-h 127.0.0.1 -p $PORT -k $TMP" -w start >/dev/null
psql -X -h 127.0.0.1 -p "$PORT" -d postgres -v ON_ERROR_STOP=1 <<'SQL'
CREATE EXTENSION pg_trgm;
CREATE TEMP TABLE benchmark_products AS
SELECT n AS id, true AS active,
       CASE WHEN n % 100 = 0 THEN 'Vitamin serum ' ELSE 'Daily product ' END || n AS name,
       'Brand ' || (n % 200) AS brand,
       'Catalogue description ' || md5(n::text) AS description,
       'Features ' || md5((n * 7)::text) AS feature_summary
FROM generate_series(1, 100000) n;
ANALYZE benchmark_products;
\echo 'Baseline substring search on 100000 synthetic rows'
EXPLAIN (ANALYZE, BUFFERS)
SELECT id FROM benchmark_products WHERE active AND
 (lower(name) LIKE '%vitamin serum%' OR lower(brand) LIKE '%vitamin serum%'
 OR lower(description) LIKE '%vitamin serum%' OR lower(feature_summary) LIKE '%vitamin serum%')
ORDER BY id LIMIT 48;
CREATE INDEX ON benchmark_products USING gin (lower(name) gin_trgm_ops);
CREATE INDEX ON benchmark_products USING gin (lower(brand) gin_trgm_ops);
CREATE INDEX ON benchmark_products USING gin (lower(description) gin_trgm_ops);
CREATE INDEX ON benchmark_products USING gin (lower(feature_summary) gin_trgm_ops);
ANALYZE benchmark_products;
\echo 'Same search with four trigram expression indexes'
EXPLAIN (ANALYZE, BUFFERS)
SELECT id FROM benchmark_products WHERE active AND
 (lower(name) LIKE '%vitamin serum%' OR lower(brand) LIKE '%vitamin serum%'
 OR lower(description) LIKE '%vitamin serum%' OR lower(feature_summary) LIKE '%vitamin serum%')
ORDER BY id LIMIT 48;
SELECT pg_size_pretty(pg_total_relation_size('benchmark_products')) AS indexed_total_size;
SQL
