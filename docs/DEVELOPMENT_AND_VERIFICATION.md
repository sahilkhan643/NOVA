# Development and verification

## Local toolchain

Use Java 21, Maven, Node.js 24, npm, Python 3.13 and PostgreSQL server tools. The isolated scripts also require `lsof`, `psql`, `openssl` and `curl`. Install PostgreSQL tools on the PATH, including `initdb`, `pg_ctl` and `createdb`. Do not run the database scripts as root.

Create the Python environment and install frontend dependencies.

```bash
python3 -m venv ai-service/.venv
ai-service/.venv/bin/pip install -r ai-service/requirements.txt
npm --prefix frontend ci
```

For Linux, install Playwright Chromium with `cd frontend && npx playwright install --with-deps chromium`. On macOS the browser runner uses installed Google Chrome when available. Set `NOVA_E2E_BROWSER_EXECUTABLE` to override the executable.

## Safe verification

```bash
bash scripts/test_backend_isolated.sh
bash scripts/test_browser_isolated.sh
bash scripts/benchmark_catalog_search.sh
```

The scripts create temporary PostgreSQL clusters on loopback ports and remove them on exit. The browser runner starts Spring Boot, Angular and FastAPI against its disposable database. It uses deterministic AI and does not require cloud credentials. Browser tests create temporary accounts, including an administrator in the isolated database. Do not point the tests at a production database.

Set `NOVA_E2E_LOAD=true` to run the small read-only load probe after browser tests. Set `NOVA_E2E_GREP` to select a Playwright test. The backend coverage report is generated at `backend/target/site/jacoco/index.html`.

## Application configuration

Copy `.env.example` into a private `.env` for local setup. Keep it out of Git. The existing launcher and profile configuration determine which database is used. Check the active Spring profile and database target before starting the application. Use a dedicated database for development.

| Setting | Purpose |
|---|---|
| `SPRING_PROFILES_ACTIVE` | Select the intended Spring configuration |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | Private JDBC connection settings |
| `JWT_SECRET` | Strong private signing key required outside explicit local development |
| `FRONTEND_ORIGIN` | Exact trusted browser origin for CORS |
| `AI_SERVICE_BASE_URL` | FastAPI service address |
| `NOVA_AI_TIMEOUT_SECONDS` | AI client timeout, clamped to 1–60 seconds |
| `NOVA_AI_REQUESTS_PER_MINUTE` | Per-client application quota |
| `NOVA_AI_GLOBAL_REQUESTS_PER_MINUTE` | Application-wide quota per instance, shared through Redis when enabled |
| `NOVA_AI_MAX_OUTPUT_TOKENS` | FastAPI provider output cap, clamped to 64–1500 |
| `NOVA_AI_OPENAI_RPM` | Per-process hosted provider request cap |
| `NOVA_CACHE_LOCAL_MAX_ENTRIES` | Maximum entries per local cache |
| `NOVA_REDIS_CACHE_ENABLED`, `NOVA_REDIS_RATE_LIMITS_ENABLED` | Enable configured Redis services |
| `REDIS_HOST`, `REDIS_PORT`, `REDIS_USERNAME`, `REDIS_PASSWORD`, `REDIS_SSL` | Private Redis connection settings |
| `NOVA_IMAGE_STORAGE`, `R2_*` | Backend-only media provider and storage configuration |
| `NOVA_API_DOCS_ENABLED` | Enable OpenAPI and Swagger UI, disabled by default outside the local profile |
| `NOVA_LOG_FORMAT` | Structured console format, default `logstash` |

Do not place credentials in Angular variables. See [JWT rotation](JWT_SECRET_ROTATION.md) and [media migration](MEDIA_MIGRATION.md) for operational guidance. The test runner never needs a hosted AI key.

## Architecture

Angular communicates with the Spring REST API. Spring owns authorization, business transactions, catalogue data and PostgreSQL persistence. Flyway owns schema history. Redis is optional for caching and shared counters. R2 stores media through the backend adapter. FastAPI provides structured advisor responses using catalogue data supplied by Spring. The deterministic provider supports local development and service fallback paths.

The admin feature routes are lazy-loaded standalone components. The storefront root still contains substantial shared state and is a candidate for further incremental extraction. API liveness is at `/api/v1/health` and database readiness is at `/api/v1/health/ready`. Local OpenAPI is at `/v3/api-docs` and Swagger UI at `/swagger-ui.html`.

## Dependency checks

`npm --prefix frontend audit` checks npm advisories. Generate the Maven coordinate tree with `mvn -B dependency:tree -DoutputType=json -DoutputFile=/path/to/tree.json` in `backend`, then run `python3 scripts/audit_maven_dependencies.py /path/to/tree.json` from the repository root. The latter sends public package coordinates and versions to OSV. CI repeats these checks. Review dependency overrides whenever Angular is upgraded.
