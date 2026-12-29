# NOVA project fix report

Verification date 16 December 2026. The baseline is [PROJECT_AUDIT_REPORT.md](PROJECT_AUDIT_REPORT.md). All database writes in verification used newly created loopback PostgreSQL instances named `nova_test`. No deployment, Git commit, cloud data migration or production storage operation was performed.

## Baseline and boundaries

The workspace already contained untracked project files. Git cannot provide a reliable before/after diff for those files. The existing ignore rules were extended for key files and credential JSON. Private environment files, runtime data and backups remain ignored. The initial isolated backend suite had 14 tests, 1 failure and 1 skipped live Redis check. The original frontend build passed. No existing Flyway migration was edited.

## Issue register

### NOVA-01 — Order cancellation race

The audit observed two cancellations restoring stock twice. Both transactions could read the old order status before locking inventory. Order transitions now lock the order before checking status and lock product rows in a stable order. Restocking checks quantity bounds. Customer/customer and customer/admin concurrency tests use PostgreSQL row locks and verify stock returns to 10 after a quantity-2 order. One cancellation succeeds and the other conflicts.

Files include `backend/src/main/java/com/nova/orders/repository/OrderRepository.java`, `orders/service/OrderService.java` and `backend/src/test/java/com/nova/integration/OrderConcurrencyIntegrationTest.java`. Verified locally with PostgreSQL. Multi-node production load remains untested.

### NOVA-02 — Wishlist CORS

PUT was missing from the allowed methods. `backend/src/main/java/com/nova/config/WebConfig.java` now permits it for the configured origin and loopback alias. The preflight test checks both trusted and untrusted origins. Playwright saves and removes a real wishlist item and reloads the page to check persistence. Previously the browser rejected the preflight.

### NOVA-03 — Error responses

Domain exceptions were masked by error handling and security dispatch. `backend/src/main/java/com/nova/config/ApiValidationExceptionHandler.java` and `SecurityConfig.java` now preserve expected status codes and return bounded, structured errors. Security remains enforced on application requests. Tests cover invalid input, authentication, authorization, missing resources and conflicts. A new moderation workflow also exposed an aggregate result-shape failure, fixed with a typed projection in `reviews/repository/ReviewRepository.java` and `reviews/service/ReviewService.java`. The latter now passes a real approval and database assertion.

### NOVA-04 — JWT signing

The public fallback signing key was removed. `config/JwtSigningKey.java`, `SecurityConfig.java`, `JwtRevocationValidator.java`, `application.yml` and `.env.example` enforce key validation and current database roles. An explicitly local profile may use an ephemeral key. Tests cover expiration, role tampering, refresh rotation, logout and revocation. Rotation guidance is in [docs/JWT_SECRET_ROTATION.md](docs/JWT_SECRET_ROTATION.md). No live secret was rotated. Deployments using the former key require manual rotation and session invalidation.

### NOVA-05 — Integration tests

The hardcoded migration count failed before workflow checks ran. `NovaCommerceIntegrationTest.java` now invokes Flyway validation and checks for pending or failed migrations. Independent tests cover concurrency, access, mail, profile and address ownership, reviews, budgets, alerts and private groups. `IsolatedDatabaseSupport.java` refuses non-loopback test databases. The isolated suite now runs 161 tests with one opt-in live Redis test skipped. See the final report for further boundaries.

### NOVA-06 — Narrow admin header

At 390 px the page measured 406 px. The signed-out return button inherited the signed-in icon button's 36 px width while containing a text label. `frontend/src/app/app.component.css` now gives the signed-out button its intrinsic width and fixes header grid placement. Chrome tests cover 320, 360, 390, 414, 768, 1024 and 1440 px. Signed-in admin routes and public routes pass document-width checks. This does not prove every modal and interaction was visually reviewed.

### NOVA-07 — Search cost

Leading-wildcard search scans and repeated category traversal were the original concerns. `catalog/service/CategoryTreeService.java` caches category descendants and `CatalogService.java` invalidates the relevant caches on category and product changes. Search suggestions are also evicted on product changes. A synthetic 100,000-row PostgreSQL plan measured 92.046 ms before and 3.912 ms with four trigram indexes. `scripts/benchmark_catalog_search.sh` reproduces the experiment. The optional concurrent index rollout is in `scripts/operations/catalog_search_trigrams.sql`. It was not applied to production or added to automatic Flyway startup. Actual catalogue plans and write overhead still need measurement.

### NOVA-08 — AI cost controls

Anonymous AI requests previously lacked shared application quotas. `ai/service/AiQuotaInterceptor.java`, `AiHttpClientFactory.java`, `config/WebConfig.java` and `ai-service/app/openai_provider.py` add bounded local and optional Redis counters, configurable timeouts and output token limits. `AdvisorClient.java` provides a catalogue-grounded fallback on service failure. Existing comparison and budget fallbacks remain. Unit tests simulate Redis outage/recovery and provider failure. The browser suite starts FastAPI with deterministic mode. No paid calls were made. Deployment-wide cost budgets and provider billing alerts remain operator work.

An additional end-to-end check found that the Java HTTP client's cleartext HTTP/2 upgrade caused the local FastAPI server to receive an empty request body. `AiHttpClientFactory.java` now explicitly uses HTTP/1.1. The isolated workflow checks actual FastAPI responses, including the advisor's local-service limitations. The browser runner raises quotas only in its disposable environment to accommodate repeated navigation. Separate quota tests exercise rejection behavior.

### NOVA-09 — Cache and rate limiting

The local cache previously had no size or TTL bound. `config/BoundedLocalCache.java` and `CacheConfig.java` add per-cache expiration and bounded entries. Redis cache TTLs remain configured and cache errors fall back to database reads. Local quota counters remain active during Redis outages. Redis limits are shared only when the configured Redis service is available. Multi-instance outage/recovery and live Upstash checks remain unverified.

### NOVA-10 — Frontend boundaries

The large root component still owns substantial storefront state. `frontend/src/app/admin.routes.ts` now lazy-loads the existing standalone admin feature pages. The header fix stays in the owning component stylesheet. The browser suite verifies signed-in admin routes and wishlist behavior. A broader extraction of root storefront state and CSS remains incremental follow-up work. No full rewrite was attempted.

### NOVA-11 — Release checks

The project lacked generated API documentation and coverage reporting. `backend/pom.xml` adds Springdoc and JaCoCo. Local profile exposes OpenAPI and Swagger UI, while other profiles default to disabled. `RequestCorrelationFilter.java`, `HealthController.java` and logging configuration add request IDs, JSON logs and database readiness. `.github/workflows/ci.yml`, Dependabot configuration, Playwright and dependency audit scripts provide repeatable checks. Local API docs and readiness were exercised. CI has been written but has not run on GitHub.

### NOVA-12 — Unavailable account features

Wallet, payment methods, coupons, membership, and returns already display explanatory availability cards in `frontend/src/app/account-dashboard.component.ts` and `.html`. The features are outside this release scope. Their existing notices were retained. No payment, wallet transaction, delivery, refund or membership backend was added. See the feature assessment in [FINAL_PROJECT_REPORT.md](FINAL_PROJECT_REPORT.md).

## Changed file inventory

The original workspace was untracked, so Git cannot distinguish all edits from pre-existing files. The main changed and added files are listed below by issue area. Paths in the backend package groups are relative to `backend/src/main/java/com/nova/`.

- Orders and errors, NOVA-01/03 — `orders/repository/OrderRepository.java`, `orders/service/OrderService.java`, `config/ApiValidationExceptionHandler.java`, `reviews/repository/ReviewRepository.java`, `reviews/service/ReviewService.java`.
- CORS and security, NOVA-02/04 — `config/WebConfig.java`, `config/SecurityConfig.java`, `config/JwtSigningKey.java`, `config/JwtRevocationValidator.java`, `docs/JWT_SECRET_ROTATION.md`, `.env.example`.
- Tests and configuration, NOVA-05/06 — `backend/src/test/java/com/nova/integration/`, `backend/src/test/java/com/nova/support/IsolatedDatabaseSupport.java`, `scripts/test_backend_isolated.sh`, `scripts/test_browser_isolated.sh`, `frontend/src/app/app.component.css`, `frontend/e2e/storefront.spec.ts`, `frontend/playwright.config.ts`.
- Search and caching, NOVA-07/09 — `catalog/service/CatalogService.java`, `catalog/service/CategoryTreeService.java`, `config/BoundedLocalCache.java`, `config/CacheConfig.java`, `scripts/benchmark_catalog_search.sh`, `scripts/operations/catalog_search_trigrams.sql`, `scripts/load_catalog_local.py`.
- AI, NOVA-08 — `ai/service/AiQuotaInterceptor.java`, `ai/service/AiHttpClientFactory.java`, `ai/service/AdvisorClient.java`, `ai/service/BudgetAdvisorClient.java`, `ai/service/ComparisonAdvisorClient.java`, `ai/service/OrderSupportService.java`, `ai/service/ReviewIntelligenceClient.java`, `ai-service/app/openai_provider.py`.
- Frontend, NOVA-10 — `frontend/src/app/admin.routes.ts`, `frontend/src/app/app.component.css`, `frontend/src/styles.css`.
- Release checks, NOVA-11 — `backend/pom.xml`, `backend/src/main/resources/application.yml`, `backend/src/main/resources/application-local.yml`, `common/HealthController.java`, `config/RequestCorrelationFilter.java`, `frontend/package.json`, `frontend/package-lock.json`, `.github/workflows/ci.yml`, `.github/dependabot.yml`, `scripts/audit_maven_dependencies.py`, `docs/DEVELOPMENT_AND_VERIFICATION.md`, `README.md`. Additional unit tests are under `backend/src/test/java/com/nova/` and `ai-service/tests/`.
- NOVA-12 was assessed in the reports. Existing availability notices were retained.
