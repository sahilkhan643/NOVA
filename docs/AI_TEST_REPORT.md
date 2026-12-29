# NOVA AI Phase 0 test report

## Scope

Verified the current architecture and isolated test setup. No application code, database schema, runtime configuration or provider was changed. The original and preview services remained running throughout. Only read-only queries and health requests were sent to those environments.

## Environment verification

| Check | Original | Preview |
| --- | --- | --- |
| PostgreSQL database | `nova`, port 5432 | `nova_preview`, port 55432 |
| Read-only transaction | Confirmed | Confirmed |
| Public tables | 39 | 42 |
| Highest successful Flyway version | V30 | V36 |
| Products | 9 | 59 |
| Orders / reviews | 0 / 0 | 0 / 0 |
| Price observations | 1 | 1 |
| Local pgvector available / installed | No / No | No / No |
| Angular HTTP | 4201 returned 200 | 4202 returned 200 |
| Spring readiness | 8081 returned 200 | 8082 returned 200 |
| FastAPI health | 8001 returned 200, deterministic | 8002 returned 200, deterministic |
| Anonymous customer recommendations | 401 | 401 |

Database checks used PostgreSQL read-only transactions. Readiness verifies a database query and does not certify external dependencies.

## Isolated regression results

Tests ran in a private temporary source copy without the project's private environment file. Each backend and browser suite created its own loopback PostgreSQL cluster with a `nova_test` database. Maven ran offline using existing dependencies. Browser tests used deterministic AI and disabled Redis integration. Temporary copies and test clusters were removed after the run.

| Suite | Result |
| --- | --- |
| Python provider unit tests | 2 passed |
| Backend isolated suite | 195 total, 0 failures, 0 errors, 3 skipped |
| Browser isolated suite | 16 passed |

The three backend skips include opt-in live R2 tests. Live R2 operations and paid OpenAI calls were not enabled. The first disposable PostgreSQL startup failed on macOS because the environment lacked a valid locale. The retry with `LC_ALL=C` passed.

## Security and reliability findings

- Spring Security protects customer and admin routes. The anonymous recommendations endpoint returned 401 on both running instances.
- FastAPI currently has no service authentication middleware. Direct access would bypass Spring's quota boundary if exposed. Phase 1 must secure the internal connection before exposing new functionality.
- Spring's AI clients validate structured responses and implement deterministic fallbacks. The provider unit tests cover a simulated outage and local quota.
- Redis-backed cache and rate-limit code has local fallbacks. The isolated suites did not verify live Redis cache isolation or invalidation.
- No real purchase or review corpus is available in either existing database. Evaluation and forecasting must label synthetic fixtures and report insufficient real data.
- V36 placement fields exist only in the preview schema. Any new migration must preserve the original and preview databases and pass approval gates.

## Limitations

No paid provider requests, live media writes, cloud migrations, Redis flushes or live customer mutations were performed. New chat, retrieval, visual search and forecasting features have not been implemented or evaluated in this phase. No model accuracy or latency improvement is claimed.

## Next gate

Phase 1 requires approval. Its scope is secure conversational AI and order support with isolated tests, customer confirmation for cart mutations, and no admin UI changes.
