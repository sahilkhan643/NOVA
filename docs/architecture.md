# NOVA architecture

The project follows the blueprint's modular-monolith boundary. Angular calls Spring Boot; Spring Boot owns catalogue and transactional facts and is the only service allowed to become the source of truth. FastAPI receives minimized, backend-selected candidates, approved reviews, or an order snapshot for AI responses and cannot change commerce data. It can call OpenAI's Responses API when a server-side key is configured, with deterministic fallback. Spring sends image uploads to Cloudinary; no provider secret is sent to the browser.

```text
Angular (4200) ── REST ──> Spring Boot (8080) ──> PostgreSQL (local or approved Supabase)
                                  ├── internal grounded AI request ──> FastAPI (8000) ──> OpenAI Responses API (optional)
                                  ├── admin product image ──> Cloudinary (default) or R2 (optional)
                                  ├── public catalogue cache / shared rate-limit counters ──> Redis (optional)
                                  └── verification and password-reset mail ──> SMTP (optional)
```

The local build includes customer and admin journeys, private social groups, order and review workflows, Cloudinary image uploads, and an optional OpenAI provider with deterministic fallback. R2 product-image storage and Redis cache/rate-limit counters are opt-in; PostgreSQL remains authoritative. The browser guest cart, saved list, and comparison remain device-local. OpenAI requests contain only the minimum feature context: advisor brief plus eligible catalogue candidates, approved review excerpts without author data, or a minimal order snapshot without email/address. Email, payment processing, visual search, and public comparison sharing remain out of scope or planned.

Cloud launch is guarded in both `run-local.sh` and Spring startup. Remote database URLs require explicit cloud mode, TLS, and approval flags. See [CLOUD_SETUP.md](CLOUD_SETUP.md), [DATABASE_MIGRATION.md](DATABASE_MIGRATION.md), and [REDIS_SETUP.md](REDIS_SETUP.md).
