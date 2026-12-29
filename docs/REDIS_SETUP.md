# NOVA Redis setup

## Connection

Spring Boot uses its managed Lettuce client and the `spring.data.redis.*` settings in `application.yml`. For Upstash, put the supplied host, port, `default` user, password, and TLS=true in the ignored `.env` file. Do not place Redis credentials in Angular or a tracked file.

Enable the features independently after connectivity is verified:

```dotenv
NOVA_REDIS_CACHE_ENABLED=true
NOVA_REDIS_RATE_LIMITS_ENABLED=true
```

## Current use

| Redis use | Cache/counter key space | TTL | Source of truth |
|---|---|---:|---|
| Catalogue search pages | `nova:cache:v1:catalog-products:*` | 30 seconds | PostgreSQL |
| Product detail | `nova:cache:v1:catalog-product:*` | 30 seconds | PostgreSQL |
| Active categories | `nova:cache:v1:catalog-categories:*` | 10 minutes | PostgreSQL |
| Active brands | `nova:cache:v1:catalog-brands:*` | 10 minutes | PostgreSQL |
| Search suggestions | `nova:cache:v1:search-suggestions:*` | 30 seconds | PostgreSQL |
| Homepage campaigns | `nova:cache:v1:storefront-homepage:*` | 2 minutes | PostgreSQL |
| Beauty banners | `nova:cache:v1:beauty-page:*` | 2 minutes | PostgreSQL |
| Admin summary | `nova:cache:v1:admin-dashboard:*` | 30 seconds | PostgreSQL |
| Login/email/social fixed-window rate counters | `nova:rate:v1:*` | 5–15 minutes by action | Redis counter with local in-process fallback |

Product imports and updates, sourced price observations, order placement/cancellation stock changes, category/brand updates, media moderation, and review changes evict their affected catalogue and admin-summary caches. If Redis cache reads/writes fail, Spring proceeds to PostgreSQL; failed invalidations rely on cache TTLs. Login/email/social throttles use Redis shared counters when enabled; on Redis failure they fall back to the existing per-process maps. Keep the cache flag off until Redis TLS/auth is validated.

Redis does not store orders, cart totals, payments, price authority, stock authority, or the existing database-backed account action tokens. Checkout continues to calculate from PostgreSQL. Cached admin summary values are display-only and never used for authorization.
