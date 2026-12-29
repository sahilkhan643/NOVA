# NOVA — AI-Powered Quick Commerce Platform

NOVA is a full-stack quick-commerce project covering product discovery, shopping carts, checkout and order management, catalogue administration, and AI-assisted shopping. The project separates the Angular storefront, Java business backend, and FastAPI AI service so that commerce decisions remain on the server.

## Project highlights

- **Storefront** — Browse categories and brands, search and filter products, compare items, manage a wishlist and cart, and follow orders.
- **Accounts** — Registration, login, JWT access and refresh tokens, profile and address management, and role-based access.
- **Admin** — Manage products, categories, brands, storefront placement, orders, accounts, reviews, and media.
- **AI shopping** — Catalogue-grounded recommendations, comparison and advisor workflows, with deterministic fallback. A conversational assistant with streaming and confirmation-based cart actions is available in the isolated preview profile.
- **Media** — Spring Boot storage adapters support Cloudflare R2 and Cloudinary. Provider configuration and credentials stay on the server.
- **Data** — PostgreSQL persistence with Flyway migrations and Spring Data JPA. Optional Redis supports caching and rate-limit counters.

## Technology stack

| Layer | Technologies |
| --- | --- |
| Frontend | Angular 21, TypeScript, RxJS, Signals, HTML, CSS |
| Backend | Java 21, Spring Boot 4.2, Spring MVC, Spring Security, Spring Data JPA, Hibernate |
| Database | PostgreSQL, Flyway |
| AI service | Python, FastAPI, Uvicorn; optional OpenAI provider |
| Storage and cache | Cloudflare R2, Cloudinary, Redis |
| Testing and tools | JUnit, Mockito, Playwright, Python unittest, Maven, Docker Compose, GitHub Actions |

Provider availability depends on configuration. OpenAI, Redis, cloud storage, and email require their own credentials and setup. The deterministic AI path works without a paid provider.

## Architecture

```mermaid
flowchart LR
    U[Customer / Admin] --> A[Angular]
    A -->|REST + JWT| B[Spring Boot]
    B --> P[(PostgreSQL)]
    B --> F[FastAPI AI service]
    F --> O[OpenAI - optional]
    B --> S[R2 / Cloudinary]
    B --> R[Redis - optional]
```

Spring Boot owns catalogue, account, order and inventory operations. The AI service receives selected context from the backend. Provider keys are never needed in Angular.

## Screenshots

Existing project screenshots from the storefront management and brand views.

| Storefront management | Shop by brand |
| --- | --- |
| [![Storefront management](output/playwright/storefront-management-desktop.png)](output/playwright/storefront-management-desktop.png) | [![Shop by brand](output/playwright/shop-by-brand.png)](output/playwright/shop-by-brand.png) |

## Local setup

### Prerequisites

Java 21, Maven, Node.js 24, npm, Python 3.13, and PostgreSQL 16 are recommended. Docker Compose can run the local PostgreSQL service.

1. Clone this repository and enter the project directory.
2. Copy the template to a private environment file.

   ```bash
   cp .env.example .env
   ```

3. Set local database settings and a strong, unique `JWT_SECRET` in `.env`. Configure optional providers only if you need them. Keep `.env` private.
4. Use a fresh local development database or review the existing schema before enabling Flyway. The launcher can initialize PostgreSQL and start services. Review its migration settings before running it.

   ```bash
   ./run-local.sh
   ```

The launcher prints the selected local URLs. Its preferred ports are 4201 for the storefront, 8081 for Spring Boot and 8001 for FastAPI. Cloud database switching and migrations are separately gated. See [cloud setup](docs/CLOUD_SETUP.md) and [database migration](docs/DATABASE_MIGRATION.md).

### Verification

```bash
npm --prefix frontend ci
npm --prefix frontend run build
bash scripts/test_backend_isolated.sh
cd ai-service
.venv/bin/python -m unittest discover -s tests -v
```

The isolated backend test script requires PostgreSQL server tools. The launcher creates the Python virtual environment when needed. Browser tests use `bash scripts/test_browser_isolated.sh` and require Playwright browser binaries. See [testing documentation](docs/TESTING_REPORT.md).

## Repository layout

```text
frontend/                 Angular storefront and admin UI
backend/
  src/main/java/          Spring Boot modules
  src/main/resources/     Configuration and Flyway migrations
  src/test/               Unit and integration tests
ai-service/
  app/                    FastAPI and AI provider logic
  tests/                  Service tests
scripts/                  Local operations and isolated verification
docs/                     Architecture, API and operations documentation
output/playwright/        Existing UI screenshots
```

## API overview

Endpoints are served under `/api/v1`. Examples include

| Area | Endpoints |
| --- | --- |
| Health | `GET /health` |
| Catalogue | `GET /products`, `GET /categories`, `GET /brands` |
| Authentication | `POST /auth/register`, `POST /auth/login`, `POST /auth/refresh` |
| Cart | `GET /cart`, `POST /cart/items` |
| Orders | `GET /orders`, `POST /orders` |
| Administration | `GET /admin/products`, `POST /admin/products` |
| Assistant preview | `POST /users/me/assistant/conversations` |

Protected routes require authentication and the appropriate role. See [API contracts](docs/api-contracts.md) and [AI API documentation](docs/AI_API_DOCUMENTATION.md).

## Security and data

PostgreSQL is the source of truth for commerce data. Flyway manages versioned schema changes and Hibernate validates the schema. Spring Security enforces role and ownership checks. Credentials belong in the private backend environment. Cloud database switching and migrations require explicit approval.

See [media migration](docs/MEDIA_MIGRATION.md), [Redis setup](docs/REDIS_SETUP.md), and [backup and restore](docs/BACKUP_AND_RESTORE.md) for operational details.

## Future improvements

- Extend the isolated assistant after evaluating retrieval quality and provider costs.
- Expand automated accessibility and performance coverage.
- Complete environment-specific cloud verification before production deployment.

## Developer

**Sahil Khan** · [GitHub](https://github.com/sahilkhan643)

### Personal skills

| Area | Skills |
| --- | --- |
| Programming | Java, C, C++, JavaScript |
| Frontend | HTML, CSS, JavaScript, React, Tailwind CSS |
| Backend | Spring Boot, Spring MVC, Spring Data JPA, Hibernate, REST APIs, Spring Security, JWT Authentication |
| Databases | MySQL, PostgreSQL, Firebase |
| Tools | Git, GitHub, Docker, Maven, IntelliJ IDEA, VS Code |
| Computer science | Data Structures and Algorithms, Object-Oriented Programming, DBMS, Operating Systems, Computer Networks |
