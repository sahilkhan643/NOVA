# NOVA cloud setup

## Current layout

```text
Angular frontend
    └─ HTTPS/REST /api/v1 → Spring Boot API
                                ├─ PostgreSQL: accounts, catalogue, prices, carts, orders, reviews, admin and social records
                                ├─ FastAPI advisor → optional server-side OpenAI
                                ├─ Cloudinary (existing default) OR Cloudflare R2 for managed public/private media
                                ├─ Redis: optional catalogue, storefront, Beauty, search and admin caches
                                └─ SMTP: optional verification and password-reset email
```

Spring Boot remains the only source of truth for product price, stock, and order facts. Guest cart, saved products, and comparison remain browser-local. Authentication remains NOVA's existing Spring Security/JWT implementation; Supabase Auth is not used. The Supabase publishable key is not needed for Spring's database connection and must not be used as a database password or sent to the backend.

## Safe defaults

- Local PostgreSQL and disabled Flyway are the defaults. The ignored `.env` selects the working local profile.
- Remote database URLs are rejected in local mode. Cloud mode requires the explicit `NOVA_CLOUD_SWITCH_APPROVED=true` flag and TLS in `DB_URL`.
- `NOVA_CLOUD_FLYWAY_APPROVED=true` is additionally required before the launcher may start Spring with Flyway enabled against a cloud database.
- The configured media provider is R2. Set `NOVA_IMAGE_STORAGE` explicitly for each deployment and verify the public URL.
- Redis cache and shared rate limits are opt-in with `NOVA_REDIS_CACHE_ENABLED=true` and `NOVA_REDIS_RATE_LIMITS_ENABLED=true`.
- Keep credentials in the ignored root `.env` file or a deployment secret store. `.env.example` contains placeholders and non-secret local defaults only.

## Supabase PostgreSQL

Set these private variables in `.env` after preparing and reviewing the target:

```dotenv
NOVA_DB_MODE=cloud
DB_URL=jdbc:postgresql://HOST:PORT/DATABASE?sslmode=require
DB_USERNAME=DATABASE_ROLE
DB_PASSWORD=DATABASE_ROLE_PASSWORD
NOVA_CLOUD_SWITCH_APPROVED=false
NOVA_CLOUD_FLYWAY_APPROVED=false
NOVA_FLYWAY_ENABLED=false
```

The cloud Spring profile maps `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD` first, then falls back to `SUPABASE_DB_URL`, `SUPABASE_DB_USERNAME`, and `SUPABASE_DB_PASSWORD`. `application.yml` defaults to the local profile, and `application-local.yml` holds the local PostgreSQL connection. HikariCP defaults to a five-connection pool with a 20-second connection timeout and TLS is enforced by the JDBC URL.

Use either the direct PostgreSQL endpoint or Supabase's session pooler for a persistent Spring backend. Supabase documents `sslmode=require` for encrypted connections and `sslmode=verify-full` plus its root certificate for server verification; `verify-full` needs a certificate path supported by the PostgreSQL driver. Check pooler connection limits before sizing Hikari. Never use a Supabase service-role/API key as a database credential. [Supabase connection guide](https://supabase.com/docs/guides/database/connecting-to-postgres)

The launcher's cloud flags are intentionally false. Do not turn them on until the database dry-run is reviewed and the user separately approves restore/cutover. The launcher enforces the cloud switch gate. Direct Spring launches bypass that launcher gate, so use the local profile for development. The Spring Flyway customizer independently requires both approval flags for remote migrations.

## Cloudflare R2

R2 is wired through the existing server-side AWS SDK for Java v2 adapter. It validates image signatures and a 5 MB image limit, stores content-addressed public objects, and keeps bucket/key/content metadata in PostgreSQL. Private documents accept PDF or image signatures up to 10 MB and use owner-checked, short-lived presigned downloads. R2 is the configured product-image provider. Cloudinary remains available as a fallback for existing media.

Configure these private values before selecting the R2 adapter:

```dotenv
NOVA_IMAGE_STORAGE=r2
R2_ACCOUNT_ID=
R2_ACCESS_KEY_ID=
R2_SECRET_ACCESS_KEY=
R2_ENDPOINT=https://ACCOUNT_ID.r2.cloudflarestorage.com
R2_PUBLIC_BUCKET=nova-assets
R2_PRIVATE_BUCKET=
R2_PUBLIC_BASE_URL=https://YOUR_PUBLIC_MEDIA_DOMAIN
NOVA_IMAGE_MAX_BYTES=5242880
```

The AWS SDK for Java v2 client uses R2's custom endpoint, region `auto`, static credentials, and path-style access. New public image objects use SHA-256 keys. Keep all credentials server-side; no keys enter Angular. Configure a separate private bucket before using private-document operations; without one, those operations fail closed. [AWS SDK endpoint configuration](https://docs.aws.amazon.com/sdk-for-java/latest/developer-guide/endpoint-config.html)

Media API contracts:

- Product image upload keeps the existing `/api/v1/admin/products/{id}/image` contract.
- Admin-managed category images and brand logos use `/api/v1/admin/media/CATEGORY_IMAGE/{categoryId}` and `/api/v1/admin/media/BRAND_LOGO/{brandId}`.
- Homepage and Beauty banners use `/api/v1/admin/media/HOMEPAGE_PROMOTION/home` and `/api/v1/admin/media/BEAUTY_BANNER/beauty`; approved assets are returned by the public `/api/v1/storefront/campaigns?placement=home|beauty` endpoint.
- Customers can upload up to five review images per review. They remain pending until an admin approves them and are hidden if the review is rejected.
- Private customer documents use `/api/v1/users/me/documents`; list, download, and delete operations enforce the authenticated owner's user ID.
- Admins review managed public media through `/api/v1/admin/media/pending`, then approve, reject, hide, or delete hidden assets. Public uploads require alt text, provenance, and an explicit rights attestation.
- Admins can inspect R2 object count, bytes, the 8/9 GB thresholds, and this process's tracked Class A/B calls at `/api/v1/admin/media/storage-usage`. Direct public image reads are served outside the API and are not included in those process-local operation counts.

Only `R2_PUBLIC_BASE_URL` is used to publish public object URLs. Point it to a domain connected to the public bucket. Do not put the private bucket behind a public custom domain. Uploaded Beauty/homepage campaign targets must use HTTPS.

## Upstash Redis

```dotenv
REDIS_HOST=YOUR_UPSTASH_HOST
REDIS_PORT=6379
REDIS_USERNAME=default
REDIS_PASSWORD=YOUR_UPSTASH_PASSWORD
REDIS_SSL=true
NOVA_REDIS_CACHE_ENABLED=true
NOVA_REDIS_RATE_LIMITS_ENABLED=true
```

Spring Boot/Lettuce reads host, port, username, password, and TLS through `spring.data.redis.*`. Redis caches public catalogue search pages, product details, category/brand lists, search suggestions, homepage campaigns, Beauty campaigns, and admin summary counts. TTLs are 30 seconds for catalogue/search/admin summary, 10 minutes for categories/brands, and 2 minutes for storefront sections. Product/category/brand changes, sourced price observations, order placement/cancellation stock changes, managed media moderation, and review changes invalidate affected catalogue/admin caches. Checkout/order pricing and stock stay PostgreSQL-authoritative. Login, email-action, and social-message limits can share fixed-window counters; if Redis is disabled or unreachable, the existing in-process counters remain as a fallback. [Spring Boot Redis connection configuration](https://docs.spring.io/spring-boot/reference/data/nosql.html), [Spring Data Redis cache TTL](https://docs.spring.io/spring-data/redis/reference/redis/redis-cache.html)

## Beauty import review

Admin import endpoints stage up to 100 Beauty product proposals per batch at `/api/v1/admin/beauty-import/batches`. Proposed price and stock fields remain unverified. Each product enters the catalogue only after an administrator confirms current price and stock with separate source references. HTTPS product/image links are retained for admin review but external media is never downloaded or copied. Product images still use the existing admin image upload and rights workflow. The static Angular collection remains a display fallback; its prices, ratings, availability, and external image URLs are not treated as verified live facts.

## Cloud check status

The configured Supabase Session Pooler credentials have been verified with a read-only PostgreSQL 17.12 connection over TLS 1.3. The public schema is empty, and the current dry-run comparison is saved at `/private/tmp/NOVA-supabase-current-dry-run-20261205.json`. The exact backup at `/Users/shahilkhan/NOVA-Backups/20261205T033806+0530` holds 39 tables, 144 rows, and Flyway V1–V30. No restore or Flyway run has been performed. For R2, the configured `nova-assets` bucket passed TLS/API verification and a temporary upload, but the configured public development URL returned HTTP 403. Bulk image migration, database-reference changes, and provider cutover must wait until public HTTPS retrieval succeeds. Keep launch and Flyway approval flags false until database restore and cutover are separately approved.
