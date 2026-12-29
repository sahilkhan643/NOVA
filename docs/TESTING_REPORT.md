# NOVA database migration and runtime verification

**Run date:** 5 December 2026 (Asia/Kolkata)

## Outcome

- The approved restore into the Supabase `public` schema completed in a single transaction without dropping existing objects. The schema was verified empty immediately before restore.
- Supabase is the active Spring Boot database at the end of this run. The cloud profile connects through the Supabase Session Pooler with TLS. The local PostgreSQL database and its data directory remain available for rollback.
- The permanent final backup is `/Users/shahilkhan/NOVA-Backups/20261205T045645+0530`. Its SHA-256 manifest verifies every database and media artifact.
- The backup contains 39 public tables and 147 rows, with Flyway V1–V30. The current Supabase database contains 39 tables and 148 rows. The sole difference from the backup is one additional `refresh_tokens` row created by an application session refresh after the snapshot; the other 38 table counts match. No token value was printed.
- All 30 Flyway history rows/checksums match. The restored schema has 304 columns, 163 constraints, 109 valid indexes, 35 sequences, and no views. Constraints are equivalent across PostgreSQL 16/17; only PostgreSQL’s deparser formatting differs. No invalid indexes or unvalidated constraints were found.

## Backup and restore

- Existing backup `/Users/shahilkhan/NOVA-Backups/20261205T033806+0530` was retained and verified.
- Fresh backup `/Users/shahilkhan/NOVA-Backups/20261205T045645+0530` is access-controlled (directory mode `0700`; files mode `0600`) and checksums pass for the dump, schema export, inventory, Flyway export, media archive, and manifest.
- The Supabase target had zero public tables, columns, constraints, indexes, sequences, and views before restore.
- `pg_restore` used `--single-transaction --exit-on-error --no-owner --no-acl --schema=public`, without `--clean`, `DROP`, or `TRUNCATE`. The restore completed. The final backup’s one newly captured refresh token was synchronized by ID without deleting target rows; the sequence was kept at least as high as the source.
- The local source remains intact. No local database records or media backups were deleted.

## Builds, services, and API checks

- The NOVA launcher builds Angular successfully and starts Spring Boot, FastAPI, and the frontend on ports 8081, 8001, and 4201.
- Spring Boot started with profile `cloud`, pool `NovaSupabasePool`, PostgreSQL 17.12, and TLS; Flyway validated V1–V30 and reported schema version 30 up to date.
- Live checks passed: frontend HTTP 200; Spring health HTTP 200; public catalogue returned 8 products; FastAPI health HTTP 200 (`deterministic` advisor); unauthenticated orders returned 401.
- The live order CORS preflight now returns HTTP 200 and allows `authorization`, `content-type`, and `idempotency-key`.
- Browser smoke checks before the final restart showed 8/8 admin products, four accounts, the admin dashboard, and zero existing orders. The public storefront after the final restart loaded the eight Supabase-backed demo catalogue products. The browser’s prior authenticated session expired during the local/cloud rollback cycle, so it was not reused after the fix.
- The Supabase dashboard Table Editor redirected to its sign-in page. PostgreSQL read-only queries verified the live table counts and the additional session row; the Table Editor UI itself was not inspected.

## Root cause and code fix

The order request includes an `Idempotency-Key` header. Spring’s CORS allowlist previously permitted only `Content-Type` and `Authorization`, so browsers rejected the order preflight before the controller ran. The allowlist now includes `Idempotency-Key`, and the integration test asserts this preflight for the configured frontend origin.

The first isolated test run used a mismatched origin and was rejected as configured. After aligning the test origin with the launcher’s `http://localhost:4201`, the isolated suite passed: **7 tests, 0 failures, 0 errors, 1 opt-in Redis test skipped**. The suite uses a disposable PostgreSQL cluster and covers authentication, role authorization, catalogue CRUD, cart, wishlist, order creation, inventory decrement, and CORS. No production database was used by the suite.

The live checkout was attempted before the CORS fix and failed at the browser preflight; it created no order. After the fix, the live preflight passed and the isolated order/inventory test passed. A live authenticated order was not retried after the browser session expired, so a real Supabase order write/cancel smoke check remains open. Supabase currently has zero orders; no payment was processed.

## Redis and object storage

- Upstash Redis TLS connectivity and its PING, temporary key lifecycle, cache put/evict, and login/email-action rate-limit test passed once. Initial attempts showed a short cache visibility delay, and service logs showed a transient Redis timeout followed by reconnect. PostgreSQL remains authoritative for business records.
- Cloudflare R2 credentials (account ID, access key, secret, endpoint, and public base URL) are absent. R2 connectivity/uploads are unverified; Cloudinary fallback remains configured. No media was uploaded.

## Current data and remaining checks

- The migrated local dataset is mostly seeded NOVA demo/sample data: eight sample catalogue products, one sample brand, four accounts, and zero orders at the last check. The storefront labels these as demo records. Supabase contains the data that was actually present locally; it cannot show separate business records that were not in the local source.
- The `refresh_tokens` count increased from 38 in the final backup to 39 in Supabase because the running application issued a session refresh. This is the newly created row confirmed in PostgreSQL; its token/hash was not exposed.
- To finish the remaining live UI check, sign in again to the NOVA browser session and repeat a no-payment order followed by cancellation. To inspect the Table Editor visually, sign in to the Supabase dashboard in the browser. R2 requires its missing private credentials before connectivity or upload verification.

## Configuration and files changed

- `run-local.sh` now exports resolved database variables to the Spring Boot process.
- `backend/src/main/java/com/nova/config/WebConfig.java` allows the order idempotency header in CORS.
- `backend/src/test/java/com/nova/integration/NovaCommerceIntegrationTest.java` asserts the order preflight with the launcher’s origin.
- `scripts/dry_run_database_migration.py` now sorts the text-rendered Flyway rank numerically so version/checksum comparisons use V1–V30 order.
- `backend/src/test/java/com/nova/config/UpstashRedisConnectionTest.java` uses bounded polling for cache visibility and cleans its temporary key.
- The private root `.env` is ignored by Git and mode `0600`. Supabase credentials remain server-side; no secrets were added to frontend code or migration reports.
