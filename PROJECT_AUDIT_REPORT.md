# NOVA technical audit

**Date:** 16 December 2026 · **Scope:** local, disposable environment. This is an audit of the current checkout, not a certification of the deployed service.

## 1. Executive summary

NOVA builds and starts from a fresh PostgreSQL schema. The local API, Angular UI and FastAPI service respond. Admin sign-in and navigation worked in Chrome with an isolated account. The customer API supported registration, login, refresh, cart, wishlist, order placement and logout in the isolated run.

**Not ready for production.** Two reproduced defects affect ordinary use: browser wishlist writes fail CORS, and simultaneous cancellation can restore the same stock twice. Error responses are also masked, and the application permits a publicly known default JWT signing key. The existing integration test stops at an outdated migration count. See the issue register before release.

The audit did not change application source, production databases, remote storage, or existing migrations. It added one isolated JUnit test and this report. Fixes below are recommendations; approval is required before implementing them.

## 2. Architecture and scope

| Layer | Implementation | Data / responsibility |
|---|---|---|
| Storefront and admin | Angular 21, TypeScript 5.9, standalone components, Vite preview | Browser state for guests; authenticated API calls for account and admin operations |
| API | Spring Boot 4.2, Java target 21, Spring Security, JPA | Modular monolith with controllers, services, repositories and DTOs |
| Database | PostgreSQL, Flyway V1–V35, HikariCP | Authoritative business data; Hibernate validates schema |
| Advisor | FastAPI, Pydantic; optional OpenAI provider | Spring supplies catalogue or order facts; deterministic fallback is available |
| Media | R2 adapter, Cloudinary compatibility and local assets | URLs and metadata in PostgreSQL; remote storage was not contacted |
| Cache / throttling | Redis options and local fallback | Redis is optional; disabled for this audit |

The default Spring profile is cloud; the isolated run explicitly selected local database settings. The launcher also supports the existing local stack. `.env` and backups were not printed or modified. The root checkout showed project files as untracked in Git, so this audit cannot establish a clean tracked baseline.

## 3. Test plan and boundaries

1. Inspect source, migrations, configuration, documentation and tests; inventory controller mappings.
2. Build Angular and the Spring package. Start a fresh PostgreSQL instance on a random loopback port with separate `nova_test` and `nova_audit` databases. Start isolated API, FastAPI and frontend on random loopback ports, with external credentials disabled.
3. Run JUnit, exercise API contracts and concurrency with newly created test users and products, then inspect database constraints and query plans.
4. Use Chrome through Playwright at desktop, tablet and mobile sizes; test admin sign-in and routes, customer actions and lazy images. Browser requests outside the temporary loopback services were blocked.
5. Measure small local read workloads and exercise deterministic AI endpoints. Stop the temporary services and remove only the disposable cluster and files created for this audit.

No production credentials, real customer records, live R2/Cloudinary objects, Supabase or Upstash were used. Cloud connectivity, real AI output quality, SMTP and external image rights are **Blocked** in this audit. Full exhaustive UI interaction and every mutation endpoint are **Not Tested**; route rendering and a status probe do not establish complete functionality.

## 4. Build and runtime results

| Check | Result | Evidence |
|---|---|---|
| Angular production build | Verified Working | `npm run build` succeeded; initial JS 1.10 MB, CSS 112.08 KB; estimated transfer 222.96 KB total |
| Spring package | Verified Working | Maven package with tests skipped succeeded; separate test run below |
| Fresh PostgreSQL startup | Verified Working | Fresh Flyway migration and Hibernate validation succeeded |
| API / FastAPI / frontend | Verified Working | Health endpoints and frontend returned HTTP 200 on isolated loopback services |
| JUnit suite | Failed | 14 discovered: 12 passed, 1 failed, 1 skipped. Failure expects 30 successful migrations, actual 35; Redis live test skipped |
| New test | Verified Working | Three `ProductImageVisibilityTest` cases passed without external services |
| Existing integration suite | Partially Working | Its single test stopped at the migration assertion; subsequent assertions did not run |
| Frontend automated suite | Not Implemented | No frontend test command or spec suite found in `frontend/package.json` / source scan; ad hoc Playwright smoke checks ran |
| Coverage | Not Implemented | No JaCoCo configuration found; no line or branch percentage claimed |

Environment: Apple Silicon arm64, Node 24.9.0, npm 11.6.0, Angular 21.2.26, TypeScript 5.9.3, esbuild 0.28.2, Maven 3.9.16, host Java 26, Java target 21, Python 3.13.5. Builds succeeded with these installed tools. Host Java is newer than the configured target; pin a supported build JDK in CI.

## 5. Feature inventory

Status applies to the specific evidence described, not every edge case in that feature. **Verified Working** = exercised successfully; **Partially Working** = only a subset was exercised or a related defect exists; **Failed** = observed failure; **Not Implemented** = explicit placeholder or missing capability; **Not Tested** = no runtime verification; **Blocked** = requires an unavailable or deliberately excluded external service.

| Feature | Status | Evidence / limit |
|---|---|---|
| Home, category and brand navigation | Partially Working | Chrome route loads and local image rendering; not every tile or filter was clicked |
| Product listing and detail | Verified Working | Public API list and detail returned 200; category UI rendered |
| Search and sorting | Partially Working | Listing supports pagination and sort; missing suggestion parameter produced a masked error; ranking quality not assessed |
| Beauty and brand directory | Partially Working | Chrome scrolled Beauty and brands pages; local image checks passed; brand filters and all product actions not fully exercised |
| Registration, login, refresh, logout | Partially Working | Successful session and rotation, old refresh rejected, logout invalidated access; duplicate registration returned wrong status |
| Customer/admin authorization | Verified Working | Anonymous admin 401, customer admin 403, admin login and dashboard navigation succeeded |
| Cart | Verified Working | Add, read, update, remove and invalid quantity tested through API |
| Wishlist | Failed | API works without browser CORS; browser PUT preflight returned 403 |
| Address and profile | Partially Working | Authenticated read endpoints probed; create/update/delete and full forms not exercised |
| Checkout, order history and receipt | Verified Working | Isolated order placement, same-key replay, history, receipt and stock decrement checked |
| Cancellation and inventory | Failed | Two concurrent cancellations succeeded and restored stock twice |
| Product administration | Partially Working | Admin create and list tested; duplicate slug returned wrong status; edits and lifecycle not exhaustively tested |
| Category and brand administration | Partially Working | Admin routes and reads checked; create/edit/status paths not exercised |
| Admin orders, accounts, reviews and dashboard | Partially Working | Authenticated pages and read APIs opened; mutations and dashboard totals not independently reconciled |
| Image lifecycle | Partially Working | Local unit tests for R2 validation and visibility passed; real upload, replacement, delete and remote sharing checks Blocked |
| Addressed images / media | Partially Working | Local browser checks only; remote CDN and R2 accessibility Blocked |
| Reviews, moderation and reports | Partially Working | Read APIs and admin pages probed; mutation and authorization matrix Not Tested |
| Budget, price alerts, rewards, referrals | Partially Working | Read endpoints probed; lifecycle and financial rules Not Tested |
| Social groups and comparison shares | Partially Working | List endpoints probed; invite, abuse and share mutation flows Not Tested |
| Notifications | Partially Working | List endpoint probed; delivery/read lifecycle Not Tested |
| AI advisor, budget, comparison, review insights, order support | Partially Working | Direct deterministic FastAPI responses succeeded; invalid advisor input returned 422. Hosted model and adversarial evaluation Blocked |
| Wallet, payments, coupons, membership, returns/refunds | Not Implemented | Account UI explicitly describes missing services; see `account-dashboard.component.ts:135` |
| OpenAPI for Spring | Not Implemented | No Spring OpenAPI dependency/configuration found; FastAPI provides its own schema |
| Supabase, R2, Cloudinary, Upstash, SMTP | Blocked | External systems excluded from this audit; do not infer live connectivity from local tests |
| Production backup/restore and disaster recovery | Not Tested | Documentation exists; no real backup restoration or recovery drill performed |

## 6. Test execution and evidence

### API and database

The isolated flow ran 42 assertions: 35 passed and 7 failed. Failures were duplicate registration (401 rather than intended 409), duplicate product (403 rather than intended 409), wishlist PUT preflight (403 rather than 200), another user's order read (403 rather than intended 404), concurrent cancellation statuses (200/200 rather than 200/409), stock after cancellation (12 rather than 10), and a second cancellation (403 rather than intended 409). The logout expectation was 204. Some failures share the same underlying issue; the test count is not a count of distinct bugs.

The concurrency test held the test product row lock while starting two cancellation requests, waited for both transactions to block, then released the lock. The original stock was 10, order quantity 2, and final stock 12. No live data was involved.

The static endpoint inventory in Appendix A contains 126 Spring mappings. A read probe covered 44 of 46 GET mappings with disposable customer/admin tokens: 35 returned 200, 9 returned 403 using missing required parameters or nonexistent IDs, and 2 external storage paths were skipped. These 403s are not nine authorization defects. Other methods were tested only where listed in the flow results; Appendix A marks the remaining paths as untested. The probe does not validate response bodies for every endpoint.

Fresh database: 39 public tables, 39 primary keys, 58 foreign keys, 109 indexes, 35 successful Flyway entries and zero failed migrations. No invalid constraints/indexes, negative stock, duplicate product slugs or orphan product category/brand names were found in the checked data. The concurrency test demonstrated an inventory inconsistency despite valid constraints. Schema counts describe the fresh local database only.

### Browser

Chrome smoke checks loaded 26 route/device combinations at 1440, 768 and 390 px. Guest `/admin/products` redirected to login as expected. An isolated admin signed in and opened dashboard, products, categories, pricing, orders, accounts, reviews, review reports and group safety. No uncaught page errors were observed in these checks. A customer clicked Save on a category page but no successful wishlist response was observed; the direct preflight test confirms the CORS failure. At 390 px, the admin login document measured 406 px wide.

Scrolling sampled all reachable content on home, everyday category, Beauty and the brand directory: 14, 2, 28 and 56 unique loaded image URLs respectively, zero broken URLs observed. Counts are per page and can overlap. This build used local assets; it does not verify R2 or all external CDN images. A couple of image requests were aborted during rapid admin navigation; the corresponding local files exist. Keyboard navigation, screen readers, every modal and every form were not exhaustively tested.

### AI and performance

Direct FastAPI advisor, budget, comparison, review insights and order support requests returned 200 with deterministic model versions; empty advisor query returned 422. No hosted model was called. Relevance and prompt-injection resistance need a separate evaluation set.

Local warm HTTP samples, 50 requests each: health p50 0.6 ms / p95 1.5 ms; products 0.7 / 1.5 ms; categories 0.6 / 1.2 ms. With 10 workers, 50 product requests measured p50 2.9 ms / p95 4.6 ms, all 200. These are short loopback samples with warm caches and a small seeded database, not production throughput. A sample `lower(name) LIKE '%…%'` plan used a sequential scan over the small catalogue. No production query plan or sustained load test was run.

At 100 users, measure connection-pool waits, p95 and error rates before sizing. At 1,000 users, shared cache, request limits and DB contention become important; at 10,000, capacity depends on workload, deployment and database limits. These are design considerations, not measured capacity claims.

## 7. Issue register

### NOVA-01 — Concurrent cancellation duplicates stock · High

**Files:** `backend/src/main/java/com/nova/orders/service/OrderService.java:127`, `:148`, `:169`; `backend/src/main/java/com/nova/orders/entity/CustomerOrder.java:24`.

**Reproduce:** In a disposable DB, place a quantity-2 order from stock 10. Hold the product row lock, send two cancel requests for the same order, then release the lock. **Expected:** one success, one conflict, stock 10. **Actual:** both 200, stock 12. **Cause:** both transactions can read PLACED before the product lock; the order row has no version or lock. **Fix:** lock the order row before checking its status, or use an atomic status transition with a checked update count; apply the same rule to admin transitions. Lock multiple products in a stable order. **Effort:** 1–2 days. **Evidence:** isolated HTTP and SQL concurrency check. **Verification:** Failed; add concurrent customer/admin cancellation tests.

### NOVA-02 — Browser wishlist PUT is rejected · High

**Files:** `backend/src/main/java/com/nova/config/WebConfig.java:24`, `backend/src/main/java/com/nova/wishlist/controller/WishlistController.java:30`.

**Reproduce:** Send OPTIONS to a wishlist item with the configured frontend Origin, `Access-Control-Request-Method: PUT` and authorization header; or click Save while signed in. **Expected:** preflight 200 and successful save. **Actual:** preflight 403; direct API PUT succeeds. **Cause:** allowed methods omit PUT. **Fix:** allow the required method for the trusted origin and add browser/preflight tests. **Effort:** <1 day. **Evidence:** isolated preflight and Chrome click. **Verification:** Failed.

### NOVA-03 — Domain errors lose their status · Medium

**Files:** `backend/src/main/java/com/nova/config/SecurityConfig.java:79`, `:103`; `backend/src/main/java/com/nova/config/ApiValidationExceptionHandler.java:9`; `backend/src/main/java/com/nova/auth/service/AuthService.java:82`; `backend/src/main/java/com/nova/catalog/service/CatalogService.java:258`.

**Reproduce:** Register an existing email, create a duplicate product slug, or request a nonexistent public product. **Expected:** conflict 409 or not found 404 with a useful response. **Actual:** duplicate registration 401, duplicate product 403, missing public product 401. Other-user order reads returned 403 instead of 404. **Cause:** services throw `ResponseStatusException`; the validation advice handles only validation errors. The deny-all security rule on the error dispatch is the likely masking mechanism; dispatch instrumentation was not enabled to prove it. **Fix:** return consistent API errors and permit the appropriate error dispatch while keeping API authorization intact. **Effort:** 1 day. **Evidence:** isolated HTTP responses and service code. **Verification:** Failed; root mechanism partly inferred.

### NOVA-04 — Public default JWT signing key · High

**Files:** `backend/src/main/resources/application.yml:66`, `backend/src/main/java/com/nova/config/SecurityConfig.java:36`, `backend/src/main/java/com/nova/config/JwtRevocationValidator.java:19`.

**Reproduce:** Inspect startup configuration without `JWT_SECRET`: a source-controlled fallback is accepted by the length check. **Expected:** production startup fails without a private random key. **Actual:** the fallback meets the length requirement. **Cause:** a public signing key can undermine role claims when deployed unchanged; the validator checks account status/version but roles come from the token. **Fix:** require a secret outside local development, rotate any deployed default and invalidate affected sessions. **Effort:** <1 day plus rotation. **Evidence:** static configuration and JWT claim handling; no live token forgery attempted. **Verification:** Partially Working; conditional deployment risk.

### NOVA-05 — Integration test stops before business checks · Medium

**Files:** `backend/src/test/java/com/nova/integration/NovaCommerceIntegrationTest.java:68`, `backend/src/main/resources/db/migration/V35__*`.

**Reproduce:** Run `scripts/test_backend_isolated.sh`. **Expected:** migration assertions match the current migrations and business checks execute. **Actual:** 30 expected, 35 found; the sole integration test fails immediately. **Cause:** hardcoded migration count drift. **Fix:** assert migration validity and the expected latest version from a maintained manifest, then split independent flows into separate tests. **Effort:** <1 day. **Evidence:** Maven test output. **Verification:** Failed.

### NOVA-06 — Admin login overflows on narrow screens · Medium

**Files:** `frontend/src/styles.css:74`, `frontend/src/styles.css:232`, `frontend/src/app/app.component.html:593`.

**Reproduce:** Open `/admin/login` at 390 px viewport in Chrome. **Expected:** no document horizontal scrolling. **Actual:** document width 406 px. **Cause:** a layout sizing conflict is suspected; the later, more specific admin rule overrides the small-screen card padding. The exact overflowing box was not established. **Fix:** inspect computed widths at 320–600 px and constrain the offending container; add viewport assertions. **Effort:** <1 day. **Evidence:** Chrome document dimensions. **Verification:** Failed.

### NOVA-07 — Search scans and category reloads can grow expensive · Medium

**Files:** `backend/src/main/java/com/nova/catalog/service/CatalogService.java:74`, `:82`, `:95`.

**Reproduce:** Run a search and inspect the query plan on a representative catalogue. **Expected:** bounded latency under target load. **Actual:** a local substring search used a sequential scan; category searches load all active categories before filtering. **Cause:** lowercased leading-wildcard predicates and per-search category traversal. **Fix:** measure at realistic scale, consider PostgreSQL text/trigram indexes and cache the category tree if justified. **Effort:** 1–3 days. **Evidence:** local EXPLAIN and code inspection; no production slowdown measured. **Verification:** Partially Working.

### NOVA-08 — Public AI endpoint needs a shared cost limit · Medium

**Files:** `backend/src/main/java/com/nova/config/SecurityConfig.java:81`, `backend/src/main/java/com/nova/ai/controller/AdvisorController.java:21`, `ai-service/app/openai_provider.py:19`.

**Reproduce:** Inspect the anonymous advisor route and provider limits when hosted AI is enabled. **Expected:** bounded cost across instances and clients. **Actual:** public access is permitted and the provider RPM cap is process local. **Cause:** no shared per-client quota established by the inspected path. **Fix:** enforce request quotas and a deployment budget before enabling paid calls. **Effort:** 1–3 days. **Evidence:** static review only; hosted calls disabled. **Verification:** Not Tested under load.

### NOVA-09 — Local cache and rate-limit state are process scoped · Medium

**Files:** `backend/src/main/java/com/nova/config/CacheConfig.java:58`, `backend/src/main/java/com/nova/auth/service/LoginRateLimiter.java:24`, `:32`, `:47`.

**Reproduce:** Run multiple API instances with Redis disabled or unavailable. **Expected:** a consistent distributed limit and bounded caches. **Actual:** local fallback is per process; the local cache is a concurrent map without a configured size/TTL here. **Cause:** the fallback design does not share state or bound cache entries. **Fix:** configure and test shared limits, bounded local caches, outage behavior and alerting. **Effort:** 1–3 days. **Evidence:** code review; distributed behavior not tested. **Verification:** Not Tested in a cluster.

### NOVA-10 — Frontend and admin logic are difficult to isolate · Low

**Files:** `frontend/src/app/app.component.ts:1`, `frontend/src/app/app.component.html:1`, `frontend/src/styles.css:1`.

**Reproduce:** Trace navigation, auth or admin changes through the root component and global CSS. **Expected:** independently testable feature boundaries. **Actual:** root component has 2,859 lines and template 751 lines; global CSS is heavily compressed and uses overlapping rules. **Cause:** accumulated feature state and styling in shared files. **Fix:** extract feature components and scoped styles incrementally with route tests. **Effort:** 1–2 weeks. **Evidence:** source inspection and mobile conflict. **Verification:** Not Tested as a refactor.

### NOVA-11 — Missing API contract and release checks · Low

**Files:** `backend/pom.xml:1`, `frontend/package.json:1`, `scripts/test_backend_isolated.sh:1`, `README.md:12`.

**Reproduce:** Inspect build scripts and dependency declarations for API docs, coverage and automated release checks. **Expected:** versioned API contract and repeatable CI checks. **Actual:** no Spring OpenAPI or JaCoCo configuration found; no frontend test command or repository CI workflow found in the scan. **Cause:** release automation is incomplete. **Fix:** add a minimal CI pipeline, API contract generation and coverage reporting after core tests are repaired. **Effort:** 2–4 days. **Evidence:** source and file inventory. **Verification:** Partially Working; local isolated runner exists.

### NOVA-12 — Customer account advertises unavailable services · Low

**Files:** `frontend/src/app/account-dashboard.component.ts:135`.

**Reproduce:** Inspect the wallet, payment methods, coupons, membership and returns sections. **Expected:** clear availability and no implied completed workflows. **Actual:** pages explicitly explain missing integrations and services. **Cause:** these features are placeholders in the current scope. **Fix:** retain clear labels or hide unavailable entry points; implement only if the product scope expands. **Effort:** <1 day for navigation labels; full services require separate design. **Evidence:** source and route smoke checks. **Verification:** Not Implemented.

## 8. Security review

| OWASP area | Assessment |
|---|---|
| Access control | Admin/customer denial and order ownership were exercised. Error masking needs repair; broad IDOR testing remains incomplete. |
| Cryptography and secrets | BCrypt password encoding and signed, revocable JWTs are present. The default signing key is a release blocker if not overridden. Session tokens are stored in browser session storage (`nova-api.service.ts:825`), so script injection could expose them. |
| Injection / XSS | JPA criteria and parameter binding are used for search; Angular interpolation provides default escaping. No comprehensive injection or browser security assessment was performed. Avoid unsafe HTML and validate inputs. |
| CSRF / CORS | Stateless bearer API disables CSRF and uses explicit origins. Cookie-based auth would require reassessment. PUT is missing from CORS. |
| Authentication abuse | Local and optional Redis counters exist; unit tests cover fallback behavior. Live shared rate limits and distributed outages were not tested. |
| Security configuration / logging | CSP and response headers configured in Spring; frontend is served separately, so confirm headers at the actual frontend host. No production logs or secrets were collected. |
| Supply chain / monitoring | Dependency audit, live alerting, security scanning and incident response were not verified. Pin toolchains and add CI checks. |

## 9. Production and interview readiness

The project has migrations, a health endpoint, a local launcher, Docker configuration and recovery guides. Before public deployment, resolve NOVA-01 through NOVA-05, require secret configuration, verify actual hosting headers and TLS, run restore drills, test cloud outages and storage lifecycle with isolated resources, add monitoring and CI, and perform realistic load/security tests. Payment and delivery services are outside this audit's current scope.

For an internship interview, the architecture offers good discussion material: transactions, JWT rotation, cache invalidation, media provenance and AI fallbacks. Be ready to demonstrate the concurrency defect and its fix, explain measured limits, and show a passing automated flow with reproducible setup. Do not present demo prices, hosted AI or cloud verification as production evidence.

### Scores

Scores are judgment-based out of 100: 40 points for working behavior, 25 for failure handling and security, 20 for automated evidence, 15 for maintainability and deployment within each category. Missing or untested evidence earns limited credit. They are not benchmark certifications.

| Area | Score | Reason |
|---|---:|---|
| Frontend | 68 | Builds and routes render; wishlist and responsive issues remain |
| Backend | 65 | Core APIs work, but cancellation and error handling fail |
| Database | 70 | Valid migrations and constraints; concurrency invariant fails |
| Security | 54 | RBAC and hashing exist; default signing key and incomplete abuse testing reduce confidence |
| Performance | 61 | Fast small local sample; no sustained load or realistic dataset |
| UI/UX | 64 | Routes and images render; narrow login overflow and incomplete flows |
| Code quality | 58 | Layered backend, large frontend root and global styles |
| Testing | 42 | Useful unit tests, one stale integration test, no maintained browser suite |
| Scalability | 49 | Pagination and optional Redis exist; pool, cache and load limits unproven |
| Production readiness | 43 | Release blockers, no verified cloud/restore or monitoring drill |
| SDE/SWE internship readiness | 70 | Strong discussion scope; needs reliable tests and documented fixes |

## 10. Roadmap

**P0 — before public release:** require a private signing key and rotate any default; fix the order transition race and prove stock is restored once. Run regression tests before deployment.

**P1 — core reliability:** fix wishlist CORS and API error status handling; repair the Flyway test assertion and split the integration test; correct mobile overflow; enforce shared limits for public AI and authentication. Verify browser flows and isolated storage lifecycle after configuration is available.

**P2 — measured improvements:** establish representative data and load targets; inspect query plans and add indexes only where justified; bound local caches; extract frontend feature boundaries; add CI, OpenAPI, coverage and browser regression tests. Verify backup restore and alerting.

**P3 — optional portfolio work:** document transaction tradeoffs, add reproducible performance results and AI relevance evaluations; extend missing account features only after defining business requirements.

## 11. Modified files and limitations

- `PROJECT_AUDIT_REPORT.md` — audit results and recommendations.
- `backend/src/test/java/com/nova/catalog/ProductImageVisibilityTest.java` — three isolated unit tests for pending, approved, hidden, replaced and cleared images.

No existing application source was edited. The flow and browser probes were temporary audit utilities. No real payment, delivery, external storage, cloud database, SMTP, OpenAI or Redis operations were performed. Approval is needed before applying application fixes or architecture changes.

## Appendix A — Spring endpoint inventory

Static controller mapping inventory, not a generated OpenAPI contract. HTTP 200 GET probes used synthetic IDs where applicable; 403 on missing inputs can reflect NOVA-03. Non-GET entries show only the specific isolated flow exercised. `Not Tested` means no runtime call was made for that mapping. Counts: DELETE 17, GET 46, PATCH 19, POST 43, PUT 1.

| Method | Path | Controller location | Runtime evidence |
|---|---|---|---|
| GET | `/api/v1/users/me/addresses` | `backend/src/main/java/com/nova/address/controller/AddressController.java:27` | HTTP 200 |
| POST | `/api/v1/users/me/addresses` | `backend/src/main/java/com/nova/address/controller/AddressController.java:30` | Not Tested |
| PATCH | `/api/v1/users/me/addresses/{addressId}` | `backend/src/main/java/com/nova/address/controller/AddressController.java:36` | Not Tested |
| DELETE | `/api/v1/users/me/addresses/{addressId}` | `backend/src/main/java/com/nova/address/controller/AddressController.java:42` | Not Tested |
| POST | `/api/v1/ai/advisor/recommendations` | `backend/src/main/java/com/nova/ai/controller/AdvisorController.java:21` | Not Tested |
| POST | `/api/v1/comparison/verdict` | `backend/src/main/java/com/nova/ai/controller/ComparisonController.java:21` | Not Tested |
| POST | `/api/v1/orders/{orderId}/support` | `backend/src/main/java/com/nova/ai/controller/OrderSupportController.java:21` | Not Tested |
| GET | `/api/v1/products/{productId}/review-insights` | `backend/src/main/java/com/nova/ai/controller/ReviewIntelligenceController.java:16` | HTTP 200 |
| GET | `/api/v1/admin/users` | `backend/src/main/java/com/nova/auth/controller/AdminUserController.java:25` | HTTP 200 |
| PATCH | `/api/v1/admin/users/{userId}/status` | `backend/src/main/java/com/nova/auth/controller/AdminUserController.java:28` | Not Tested |
| PATCH | `/api/v1/admin/users/{userId}/role` | `backend/src/main/java/com/nova/auth/controller/AdminUserController.java:34` | Not Tested |
| POST | `/api/v1/auth/register` | `backend/src/main/java/com/nova/auth/controller/AuthController.java:41` | 200 / duplicate 401 |
| POST | `/api/v1/auth/email-verification/request` | `backend/src/main/java/com/nova/auth/controller/AuthController.java:46` | Not Tested |
| POST | `/api/v1/auth/email-verification/confirm` | `backend/src/main/java/com/nova/auth/controller/AuthController.java:55` | Not Tested |
| POST | `/api/v1/auth/password-reset/request` | `backend/src/main/java/com/nova/auth/controller/AuthController.java:61` | Not Tested |
| POST | `/api/v1/auth/password-reset/confirm` | `backend/src/main/java/com/nova/auth/controller/AuthController.java:70` | Not Tested |
| POST | `/api/v1/auth/login` | `backend/src/main/java/com/nova/auth/controller/AuthController.java:76` | 200 |
| POST | `/api/v1/auth/refresh` | `backend/src/main/java/com/nova/auth/controller/AuthController.java:81` | 200 / reused 401 |
| POST | `/api/v1/auth/logout` | `backend/src/main/java/com/nova/auth/controller/AuthController.java:86` | 204 |
| GET | `/api/v1/users/me` | `backend/src/main/java/com/nova/auth/controller/AuthController.java:92` | HTTP 200 |
| GET | `/api/v1/users/me/profile` | `backend/src/main/java/com/nova/auth/controller/ProfileController.java:21` | HTTP 200 |
| PATCH | `/api/v1/users/me/profile` | `backend/src/main/java/com/nova/auth/controller/ProfileController.java:24` | Not Tested |
| GET | `/api/v1/admin/beauty-import/batches` | `backend/src/main/java/com/nova/beautyimport/controller/AdminBeautyImportController.java:28` | HTTP 200 |
| POST | `/api/v1/admin/beauty-import/batches` | `backend/src/main/java/com/nova/beautyimport/controller/AdminBeautyImportController.java:31` | Not Tested |
| GET | `/api/v1/admin/beauty-import/batches/{batchId}/items` | `backend/src/main/java/com/nova/beautyimport/controller/AdminBeautyImportController.java:38` | HTTP 403 |
| POST | `/api/v1/admin/beauty-import/batches/{batchId}/items/{itemId}/approve` | `backend/src/main/java/com/nova/beautyimport/controller/AdminBeautyImportController.java:41` | Not Tested |
| POST | `/api/v1/admin/beauty-import/batches/{batchId}/items/{itemId}/reject` | `backend/src/main/java/com/nova/beautyimport/controller/AdminBeautyImportController.java:48` | Not Tested |
| POST | `/api/v1/budgets` | `backend/src/main/java/com/nova/budget/controller/BudgetController.java:31` | Not Tested |
| GET | `/api/v1/budgets` | `backend/src/main/java/com/nova/budget/controller/BudgetController.java:37` | HTTP 200 |
| GET | `/api/v1/budgets/{budgetId}` | `backend/src/main/java/com/nova/budget/controller/BudgetController.java:40` | HTTP 403 |
| PATCH | `/api/v1/budgets/{budgetId}` | `backend/src/main/java/com/nova/budget/controller/BudgetController.java:45` | Not Tested |
| DELETE | `/api/v1/budgets/{budgetId}` | `backend/src/main/java/com/nova/budget/controller/BudgetController.java:51` | Not Tested |
| POST | `/api/v1/budgets/{budgetId}/items` | `backend/src/main/java/com/nova/budget/controller/BudgetController.java:57` | Not Tested |
| DELETE | `/api/v1/budgets/{budgetId}/items/{itemId}` | `backend/src/main/java/com/nova/budget/controller/BudgetController.java:63` | Not Tested |
| GET | `/api/v1/budgets/{budgetId}/suggestions` | `backend/src/main/java/com/nova/budget/controller/BudgetController.java:69` | HTTP 403 |
| GET | `/api/v1/cart` | `backend/src/main/java/com/nova/cart/controller/CartController.java:25` | HTTP 200 |
| POST | `/api/v1/cart/items` | `backend/src/main/java/com/nova/cart/controller/CartController.java:27` | 200 / invalid 400 |
| PATCH | `/api/v1/cart/items/{itemId}` | `backend/src/main/java/com/nova/cart/controller/CartController.java:31` | 200 |
| DELETE | `/api/v1/cart/items/{itemId}` | `backend/src/main/java/com/nova/cart/controller/CartController.java:36` | 200 |
| GET | `/api/v1/admin/dashboard/summary` | `backend/src/main/java/com/nova/catalog/controller/AdminDashboardController.java:16` | HTTP 200 |
| GET | `/api/v1/products` | `backend/src/main/java/com/nova/catalog/controller/CatalogController.java:38` | HTTP 200 |
| GET | `/api/v1/products/suggestions` | `backend/src/main/java/com/nova/catalog/controller/CatalogController.java:48` | HTTP 403 |
| GET | `/api/v1/products/{slug}` | `backend/src/main/java/com/nova/catalog/controller/CatalogController.java:53` | HTTP 200 |
| GET | `/api/v1/categories` | `backend/src/main/java/com/nova/catalog/controller/CatalogController.java:58` | HTTP 200 |
| GET | `/api/v1/brands` | `backend/src/main/java/com/nova/catalog/controller/CatalogController.java:63` | HTTP 200 |
| GET | `/api/v1/admin/categories` | `backend/src/main/java/com/nova/catalog/controller/CatalogController.java:66` | HTTP 200 |
| POST | `/api/v1/admin/categories` | `backend/src/main/java/com/nova/catalog/controller/CatalogController.java:69` | Not Tested |
| PATCH | `/api/v1/admin/categories/{categoryId}` | `backend/src/main/java/com/nova/catalog/controller/CatalogController.java:75` | Not Tested |
| PATCH | `/api/v1/admin/categories/{categoryId}/status` | `backend/src/main/java/com/nova/catalog/controller/CatalogController.java:80` | Not Tested |
| GET | `/api/v1/admin/brands` | `backend/src/main/java/com/nova/catalog/controller/CatalogController.java:85` | HTTP 200 |
| POST | `/api/v1/admin/brands` | `backend/src/main/java/com/nova/catalog/controller/CatalogController.java:88` | Not Tested |
| PATCH | `/api/v1/admin/brands/{brandId}` | `backend/src/main/java/com/nova/catalog/controller/CatalogController.java:94` | Not Tested |
| PATCH | `/api/v1/admin/brands/{brandId}/status` | `backend/src/main/java/com/nova/catalog/controller/CatalogController.java:99` | Not Tested |
| GET | `/api/v1/admin/products` | `backend/src/main/java/com/nova/catalog/controller/CatalogController.java:104` | HTTP 200 |
| POST | `/api/v1/admin/products` | `backend/src/main/java/com/nova/catalog/controller/CatalogController.java:107` | 201 / duplicate 403 |
| PATCH | `/api/v1/admin/products/{productId}` | `backend/src/main/java/com/nova/catalog/controller/CatalogController.java:113` | Not Tested |
| PATCH | `/api/v1/admin/products/{productId}/status` | `backend/src/main/java/com/nova/catalog/controller/CatalogController.java:118` | Not Tested |
| GET | `/api/v1/health` | `backend/src/main/java/com/nova/common/HealthController.java:12` | HTTP 200 |
| GET | `/api/v1/admin/media/storage-usage` | `backend/src/main/java/com/nova/images/controller/MediaAssetAdminController.java:36` | skipped external storage |
| GET | `/api/v1/admin/media/pending` | `backend/src/main/java/com/nova/images/controller/MediaAssetAdminController.java:44` | HTTP 200 |
| POST | `/api/v1/admin/media/{assetType}/{ownerKey}` | `backend/src/main/java/com/nova/images/controller/MediaAssetAdminController.java:47` | Not Tested |
| PATCH | `/api/v1/admin/media/{assetId}/status` | `backend/src/main/java/com/nova/images/controller/MediaAssetAdminController.java:65` | Not Tested |
| DELETE | `/api/v1/admin/media/{assetId}` | `backend/src/main/java/com/nova/images/controller/MediaAssetAdminController.java:70` | Not Tested |
| GET | `/api/v1/users/me/documents` | `backend/src/main/java/com/nova/images/controller/PrivateDocumentController.java:28` | HTTP 200 |
| POST | `/api/v1/users/me/documents` | `backend/src/main/java/com/nova/images/controller/PrivateDocumentController.java:33` | Not Tested |
| GET | `/api/v1/users/me/documents/{documentId}/download` | `backend/src/main/java/com/nova/images/controller/PrivateDocumentController.java:41` | skipped external storage |
| DELETE | `/api/v1/users/me/documents/{documentId}` | `backend/src/main/java/com/nova/images/controller/PrivateDocumentController.java:46` | Not Tested |
| POST | `/api/v1/admin/products/{productId}/image` | `backend/src/main/java/com/nova/images/controller/ProductImageAdminController.java:28` | Not Tested |
| PATCH | `/api/v1/admin/products/{productId}/image/status` | `backend/src/main/java/com/nova/images/controller/ProductImageAdminController.java:40` | Not Tested |
| PATCH | `/api/v1/admin/products/{productId}/image/moderation` | `backend/src/main/java/com/nova/images/controller/ProductImageAdminController.java:48` | Not Tested |
| DELETE | `/api/v1/admin/products/{productId}/image` | `backend/src/main/java/com/nova/images/controller/ProductImageAdminController.java:54` | Not Tested |
| GET | `/api/v1/storefront/campaigns` | `backend/src/main/java/com/nova/images/controller/StorefrontMediaController.java:21` | HTTP 403 |
| GET | `/api/v1/admin/orders` | `backend/src/main/java/com/nova/orders/controller/AdminOrderController.java:22` | HTTP 200 |
| PATCH | `/api/v1/admin/orders/{orderId}/status` | `backend/src/main/java/com/nova/orders/controller/AdminOrderController.java:25` | Not Tested |
| POST | `/api/v1/orders` | `backend/src/main/java/com/nova/orders/controller/OrderController.java:24` | 200 / replay 200 |
| GET | `/api/v1/orders` | `backend/src/main/java/com/nova/orders/controller/OrderController.java:30` | HTTP 200 |
| GET | `/api/v1/orders/{orderId}` | `backend/src/main/java/com/nova/orders/controller/OrderController.java:32` | HTTP 403 |
| GET | `/api/v1/orders/{orderId}/receipt` | `backend/src/main/java/com/nova/orders/controller/OrderController.java:36` | HTTP 403 |
| POST | `/api/v1/orders/{orderId}/cancel` | `backend/src/main/java/com/nova/orders/controller/OrderController.java:40` | 200 twice concurrently; second sequential 403 |
| GET | `/api/v1/notifications` | `backend/src/main/java/com/nova/price/controller/NotificationController.java:21` | HTTP 200 |
| PATCH | `/api/v1/notifications/{notificationId}/read` | `backend/src/main/java/com/nova/price/controller/NotificationController.java:26` | Not Tested |
| PATCH | `/api/v1/notifications/read-all` | `backend/src/main/java/com/nova/price/controller/NotificationController.java:31` | Not Tested |
| GET | `/api/v1/products/{productId}/price-history` | `backend/src/main/java/com/nova/price/controller/PriceController.java:30` | HTTP 200 |
| POST | `/api/v1/admin/products/{productId}/price-observations` | `backend/src/main/java/com/nova/price/controller/PriceController.java:33` | Not Tested |
| POST | `/api/v1/price-alerts` | `backend/src/main/java/com/nova/price/controller/PriceController.java:38` | Not Tested |
| GET | `/api/v1/price-alerts` | `backend/src/main/java/com/nova/price/controller/PriceController.java:44` | HTTP 200 |
| PATCH | `/api/v1/price-alerts/{alertId}` | `backend/src/main/java/com/nova/price/controller/PriceController.java:47` | Not Tested |
| DELETE | `/api/v1/price-alerts/{alertId}` | `backend/src/main/java/com/nova/price/controller/PriceController.java:53` | Not Tested |
| GET | `/api/v1/recommendations/for-you` | `backend/src/main/java/com/nova/recommendations/controller/RecommendationController.java:18` | HTTP 200 |
| GET | `/api/v1/products/{productId}/reviews` | `backend/src/main/java/com/nova/reviews/controller/ReviewController.java:40` | HTTP 200 |
| POST | `/api/v1/products/{productId}/reviews` | `backend/src/main/java/com/nova/reviews/controller/ReviewController.java:48` | Not Tested |
| POST | `/api/v1/products/{productId}/reviews/{reviewId}/images` | `backend/src/main/java/com/nova/reviews/controller/ReviewController.java:54` | Not Tested |
| POST | `/api/v1/products/{productId}/reviews/{reviewId}/helpful` | `backend/src/main/java/com/nova/reviews/controller/ReviewController.java:67` | Not Tested |
| DELETE | `/api/v1/products/{productId}/reviews/{reviewId}/helpful` | `backend/src/main/java/com/nova/reviews/controller/ReviewController.java:73` | Not Tested |
| POST | `/api/v1/products/{productId}/reviews/{reviewId}/reports` | `backend/src/main/java/com/nova/reviews/controller/ReviewController.java:79` | Not Tested |
| GET | `/api/v1/admin/reviews/pending` | `backend/src/main/java/com/nova/reviews/controller/ReviewController.java:85` | HTTP 200 |
| POST | `/api/v1/admin/reviews/{reviewId}/{decision}` | `backend/src/main/java/com/nova/reviews/controller/ReviewController.java:91` | Not Tested |
| GET | `/api/v1/admin/review-reports/pending` | `backend/src/main/java/com/nova/reviews/controller/ReviewController.java:96` | HTTP 200 |
| POST | `/api/v1/admin/review-reports/{reportId}/{decision}` | `backend/src/main/java/com/nova/reviews/controller/ReviewController.java:102` | Not Tested |
| GET | `/api/v1/referrals/me` | `backend/src/main/java/com/nova/rewards/controller/ReferralController.java:17` | HTTP 200 |
| GET | `/api/v1/rewards` | `backend/src/main/java/com/nova/rewards/controller/RewardsController.java:18` | HTTP 200 |
| GET | `/api/v1/admin/social/message-reports` | `backend/src/main/java/com/nova/social/controller/AdminSocialModerationController.java:19` | HTTP 200 |
| POST | `/api/v1/admin/social/message-reports/{reportId}/{decision}` | `backend/src/main/java/com/nova/social/controller/AdminSocialModerationController.java:24` | Not Tested |
| POST | `/api/v1/comparison/shares` | `backend/src/main/java/com/nova/social/controller/ComparisonShareController.java:27` | Not Tested |
| GET | `/api/v1/comparison/shares` | `backend/src/main/java/com/nova/social/controller/ComparisonShareController.java:34` | HTTP 200 |
| GET | `/api/v1/comparison/shares/{token}` | `backend/src/main/java/com/nova/social/controller/ComparisonShareController.java:39` | HTTP 403 |
| DELETE | `/api/v1/comparison/shares/{shareId}` | `backend/src/main/java/com/nova/social/controller/ComparisonShareController.java:42` | Not Tested |
| POST | `/api/v1/social/groups` | `backend/src/main/java/com/nova/social/controller/SocialShoppingController.java:38` | Not Tested |
| GET | `/api/v1/social/groups` | `backend/src/main/java/com/nova/social/controller/SocialShoppingController.java:44` | HTTP 200 |
| GET | `/api/v1/social/groups/{groupId}` | `backend/src/main/java/com/nova/social/controller/SocialShoppingController.java:49` | HTTP 403 |
| POST | `/api/v1/social/groups/{groupId}/invites` | `backend/src/main/java/com/nova/social/controller/SocialShoppingController.java:61` | Not Tested |
| DELETE | `/api/v1/social/groups/{groupId}/invites/{inviteId}` | `backend/src/main/java/com/nova/social/controller/SocialShoppingController.java:68` | Not Tested |
| POST | `/api/v1/social/invites/{token}/accept` | `backend/src/main/java/com/nova/social/controller/SocialShoppingController.java:74` | Not Tested |
| POST | `/api/v1/social/groups/{groupId}/messages` | `backend/src/main/java/com/nova/social/controller/SocialShoppingController.java:79` | Not Tested |
| POST | `/api/v1/social/groups/{groupId}/messages/{messageId}/reports` | `backend/src/main/java/com/nova/social/controller/SocialShoppingController.java:86` | Not Tested |
| GET | `/api/v1/social/blocks` | `backend/src/main/java/com/nova/social/controller/SocialShoppingController.java:95` | HTTP 200 |
| POST | `/api/v1/social/blocks/{blockedUserId}` | `backend/src/main/java/com/nova/social/controller/SocialShoppingController.java:100` | Not Tested |
| DELETE | `/api/v1/social/blocks/{blockedUserId}` | `backend/src/main/java/com/nova/social/controller/SocialShoppingController.java:105` | Not Tested |
| POST | `/api/v1/social/groups/{groupId}/products` | `backend/src/main/java/com/nova/social/controller/SocialShoppingController.java:110` | Not Tested |
| DELETE | `/api/v1/social/groups/{groupId}/products/{productId}` | `backend/src/main/java/com/nova/social/controller/SocialShoppingController.java:117` | Not Tested |
| DELETE | `/api/v1/social/groups/{groupId}/members/me` | `backend/src/main/java/com/nova/social/controller/SocialShoppingController.java:123` | Not Tested |
| DELETE | `/api/v1/social/groups/{groupId}/members/{memberId}` | `backend/src/main/java/com/nova/social/controller/SocialShoppingController.java:129` | Not Tested |
| DELETE | `/api/v1/social/groups/{groupId}` | `backend/src/main/java/com/nova/social/controller/SocialShoppingController.java:135` | Not Tested |
| GET | `/api/v1/wishlist` | `backend/src/main/java/com/nova/wishlist/controller/WishlistController.java:25` | HTTP 200 |
| PUT | `/api/v1/wishlist/{productId}` | `backend/src/main/java/com/nova/wishlist/controller/WishlistController.java:30` | 204; preflight 403 |
| DELETE | `/api/v1/wishlist/{productId}` | `backend/src/main/java/com/nova/wishlist/controller/WishlistController.java:36` | 204 |

## Appendix B — FastAPI endpoints

| Method | Path | Source | Runtime evidence |
|---|---|---|---|
| GET | `/api/v1/health` | `ai-service/app/main.py:217` | HTTP 200 in isolated service |
| POST | `/api/v1/advisor/recommendations` | `ai-service/app/main.py:222` | HTTP 200 in isolated service; invalid advisor input 422 |
| POST | `/api/v1/budget/suggestions` | `ai-service/app/main.py:349` | HTTP 200 in isolated service |
| POST | `/api/v1/comparison/verdict` | `ai-service/app/main.py:429` | HTTP 200 in isolated service |
| POST | `/api/v1/review-intelligence/insights` | `ai-service/app/main.py:508` | HTTP 200 in isolated service |
| POST | `/api/v1/order-support/answer` | `ai-service/app/main.py:585` | HTTP 200 in isolated service |
