# NOVA system audit

Audit date 16 December 2026. Results are specific to the current local workspace and the configured cloud services. No existing database records, schemas, backups or media were migrated, reset or deleted.

## Executive result

The local application is healthy. Supabase remains **unavailable**. The configured shared pooler returns “tenant or user not found”, and the direct hostname derived from the configured project reference fails DNS resolution. The exact Supabase project state and correct connection details require an authenticated Dashboard check. No remote schema or data could be inspected.

Production readiness is **59/100**, an engineering assessment rather than a certification. The scoring weights are functional coverage 27/35, database and recovery 7/20, security 12/20, operations 9/15 and AI readiness 4/10. Cloud database access, deployment hardening and real retail data remain release blockers.

## Database findings

| Check | Actual result |
|---|---|
| Local PostgreSQL | Accepting connections on 5432, PostgreSQL 16.16 |
| Local schema | 39 public tables, 30 successful Flyway versions, zero failed history entries |
| Local records | 8 products, 4 users, 0 orders at inspection time |
| Flyway checksums | All 30 applied scripts match their recorded CRC32 checksums |
| Pending repository SQL | V31–V35 are present and unapplied locally |
| Session pooler | Port 5432 resolves, TLS required, tenant/user not found |
| Transaction pooler | Port 6543 resolves, tenant/user not found |
| Derived direct connection | Project-specific hostname failed DNS |
| Supabase schema and TLS to database | Unverified; connection never reached a usable database |

The configured username has the expected shared-pooler shape and a project reference. The pooler cannot map that reference and role to a tenant on the configured host. A wrong project reference, wrong regional pooler host or unavailable project can produce this result. The DNS failure also points to the project-specific configuration. The precise Dashboard-side cause remains unconfirmed. A password error was not established.

Use the project Dashboard’s **Connect → Session pooler** details to confirm the host, port, database and username. Update the private environment file with the verified details and database password. Keep TLS enabled. A publishable API key is not a PostgreSQL password. The direct endpoint may require IPv6 connectivity once DNS resolves. For production, configure certificate verification using the appropriate trusted CA.

Run `scripts/audit_supabase_connection.py --direct --transaction` with the private environment loaded. After it connects, use the existing read-only `scripts/dry_run_database_migration.py --inspect` with explicitly configured source and target variables. Review schema, constraints, indexes, sequences, counts and Flyway history. Request approval before any migration or primary switch.

## Services and functionality

| Area | Evidence |
|---|---|
| Local frontend, backend and AI | HTTP 200 on 4201, 8081 health and 8001 health |
| Storefront and admin | Live browser home and admin products showed loaded images and no captured console errors. Isolated Playwright smoke tests cover responsive public and admin routes at 320–1440 px |
| API authorization | 128 discovered method/path combinations checked with anonymous or missing-input requests; protected routes returned 401/403 and no tested case returned 5xx |
| Authentication | Isolated registration, login, refresh rotation, revoked/expired/elevated JWT rejection, logout and password-reset token tests passed |
| Commerce | Isolated product CRUD, category/brand rules, search, cart, wishlist, checkout, stock updates, cancellation and concurrent orders tested |
| Admin | Isolated catalogue, account, order, review and dashboard operations tested. Beauty import and social moderation tests are included |
| R2 | Real isolated upload, replacement, moderation, visibility, shared-object retention and deletion tested. Public HTTPS bytes matched uploaded bytes |
| R2 browser loading | 186/186 mapped R2 assets and 19/19 existing Swiss Beauty CDN images loaded in headless Chrome. No external images were rehosted |
| Redis | Real Upstash TLS PING, temporary key TTL, cache round-trip/eviction and rate limits passed with unique test keys and cleanup |
| AI | All five FastAPI features returned valid deterministic responses. Spring advisor, comparison and review-insights returned 200. Isolated browser tests also exercise budget suggestions and order support |
| AI provider | Running service reports deterministic mode. No hosted OpenAI key is configured and hosted model quality or availability was not verified |
| Mail | One-time verification and reset flows passed with a mocked mail sender. Actual SMTP delivery remains unverified |
| Private documents | Private R2 bucket is not configured. Live signed-download lifecycle remains unverified |

## Security and incomplete features

- The previously shared database and R2 credentials should be rotated in their respective consoles and updated in the private environment. Never paste replacement secrets into chat.
- The frontend preview returned no CSP or framing headers. Configure these at the production web server, alongside HTTPS and appropriate connection and image origins. Backend security headers were present.
- Registration and refresh endpoints are public and do not have the login-specific rate limiter. Add abuse controls and edge limits before public deployment.
- Password checking short-circuits for unknown accounts. Assess timing enumeration and consider a constant-work verification path. Registration currently reports duplicate accounts.
- Public image validation checks file signatures and byte limits. Add full image decoding, pixel limits and scanning before accepting untrusted uploads at scale.
- Remote cache failures fall back to PostgreSQL or local rate counters. Multi-instance rate limits can become weaker during Redis outages. Monitor this and decide on a deployment-specific fail-closed policy.
- JWTs are held in browser session storage, which requires strong frontend XSS controls. Local ephemeral signing keys invalidate sessions after a restart. Provision a managed stable key for deployment.
- npm initially reported a moderate semver ReDoS advisory. A targeted patch to 7.8.6 cleared the current npm audit. OSV reported no findings across 206 Maven coordinates. These scans do not replace penetration testing.
- Wallet, payment methods, coupons, membership, returns and verified savings are placeholder or integration-needed screens. Payment processing is intentionally outside the requested scope. Beauty reference previews contain illustrative prices and cannot be ordered.
- Catalogue examples and AI explanations may use demo data. Confirm image rights, stock, pricing and product provenance before selling.

## Performance

The isolated load probe sent 100 catalogue searches with eight workers. It measured 277.2 requests/second, p50 1.5 ms, p95 338.5 ms and zero errors. Backend RSS rose from 320,704 to 337,824 KiB. The small seeded dataset and warm cache limit the result. Benchmark representative data, sustained concurrency and database pool saturation before rollout.

## Changes made

- `.env` now selects local PostgreSQL, disables Flyway and closes both cloud approval gates. The file remains private with mode 0600. No credentials are included here.
- `.env.example`, `run-local.sh`, and `backend/src/main/resources/application.yml` default to local operation with migrations disabled.
- `FlywayApprovalConfig.java` prevents remote Flyway migrations without both approval flags, including direct Spring launches. Added unit tests.
- `MediaAssetService.java` retains hidden and rejected media objects for later review. Only explicit deletion removes an unreferenced object. Added unit and live R2 lifecycle tests.
- `frontend/package.json` and `package-lock.json` apply the targeted semver patch. Only one installed lockfile package changed.
- Added a favicon, expanded browser smoke diagnostics and admin route coverage, and added isolated admin workflow tests.
- Added `scripts/audit_supabase_connection.py`, `scripts/audit_local_schema.py`, `scripts/audit_ai_services.py`, and `frontend/scripts/audit-r2-browser.mjs`. Updated isolated test runners and cloud migration guidance.

## Verification and limitations

Angular development and production builds succeeded. Browser smoke tests passed 12/12. The final backend suite ran 170 tests with 169 passing and one opt-in Redis test skipped; the separate live Redis test passed. The backend uses a disposable local PostgreSQL cluster for write tests. Both live R2 lifecycle tests passed, including category, brand, beauty banner and homepage promotion moderation. They create unique random objects only after confirming they do not already exist and remove only those test objects. The existing local application was kept running throughout. New backend code requires a future restart to take effect.

Modified and added files

- `.env` (private, ignored), `.env.example`, `run-local.sh`
- `backend/src/main/resources/application.yml`
- `backend/src/main/java/com/nova/config/FlywayApprovalConfig.java`
- `backend/src/main/java/com/nova/images/service/MediaAssetService.java`
- `backend/src/test/java/com/nova/config/FlywayApprovalConfigTest.java`
- `backend/src/test/java/com/nova/config/UpstashRedisConnectionTest.java`
- `backend/src/test/java/com/nova/integration/BusinessWorkflowIntegrationTest.java`
- `backend/src/test/java/com/nova/integration/R2LiveLifecycleIntegrationTest.java`
- `backend/src/test/java/com/nova/images/service/MediaAssetRollbackSafetyTest.java`
- `frontend/package.json`, `frontend/package-lock.json`, `frontend/e2e/storefront.spec.ts`
- `frontend/src/index.html`, `frontend/src/assets/nova-icon.svg`, `frontend/scripts/audit-r2-browser.mjs`
- `scripts/audit_supabase_connection.py`, `scripts/audit_local_schema.py`, `scripts/audit_ai_services.py`
- `scripts/test_backend_isolated.sh`, `scripts/test_browser_isolated.sh`
- `docs/CLOUD_SETUP.md`, `docs/DATABASE_MIGRATION.md`, `NOVA_CURRENT_AUDIT.md`

The API matrix verifies access and missing-input handling across discovered mappings. It does not prove every possible request body, role combination or failure mode. The browser tests cover representative routes and widths. Isolated browser tests deliberately lack R2 credentials, so the storage-usage widget’s 503 and its visible unavailable message are checked as a degraded state. Live R2 lifecycle tests are separate.

## Priority action plan

1. **P0** Sign in to the Supabase Dashboard, verify the actual project and copy its Session pooler details to the private environment. Rerun read-only checks. Keep local as primary.
2. **P0** Once reachable, compare schemas and counts, review the dry run and backups, and request separate approvals for migration and switching the primary database.
3. **P0** Rotate previously shared credentials, provision a managed JWT signing secret and secure the production frontend with HTTPS and security headers.
4. **P1** Add registration and refresh abuse controls, improve upload validation, and exercise distributed Redis outage behavior.
5. **P1** Configure and test the private R2 bucket if private documents are needed. Configure a production custom domain and cache policy for public media.
6. **P1** Configure and verify SMTP and hosted AI only if required for launch. Use a non-production account and synthetic prompts for external tests.
7. **P2** Validate actual catalogue content, rights, inventory, representative load and operational alerting. Prioritize placeholder features with the owner.

## Reference guidance

- [Supabase tenant or user not found troubleshooting](https://supabase.com/kb/troubleshooting/tenant-or-user-not-found)
- [Supabase PostgreSQL connection options](https://supabase.com/docs/guides/database/connecting-to-postgres)
- [Semver advisory](https://github.com/advisories/GHSA-rfgr-cjwv-66j6)
