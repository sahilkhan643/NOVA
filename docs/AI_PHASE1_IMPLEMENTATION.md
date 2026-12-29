# NOVA Phase 1 — Shopping Assistant

## Scope and status

Phase 1 runs in an isolated preview. The customer storefront has a floating assistant with saved conversations, catalogue cards, follow-ups, comparison, budget and availability queries, price observations, owned order status and confirmed cart additions. The admin UI is unchanged. The preview uses deterministic intent classification. Live OpenAI calls were **not** approved or tested. No Supabase or R2 configuration was changed.

The assistant is disabled by default. The V37 migration lives in `backend/src/main/resources/db/assistant-preview` and is only included by the `assistant-preview` profile. `AssistantPreviewGuard` rejects non-loopback targets, cloud profiles and missing isolation or Flyway settings. The test-only `nova_test` exception also requires `NOVA_ISOLATED_TEST_DATABASE=true`. The existing remote Flyway approval gate remains in place. V37 is an additive preview migration.

## Architecture

```mermaid
flowchart LR
  UI[Angular chat] -->|JWT, HTTPS in deployment| API[Spring assistant API]
  API --> Auth[Spring Security and ownership checks]
  API -->|bounded intent request, internal bearer| AI[FastAPI planner]
  AI -->|only after separate approval| OA[OpenAI structured intent]
  API --> Tools[Allowlisted Java tools]
  Tools --> Catalog[Catalogue services]
  Tools --> Business[Cart, orders, price services]
  Catalog --> DB[(PostgreSQL)]
  Business --> DB
  API --> DB
  Catalog -. 30-second catalogue cache .-> Redis[(Existing Redis or bounded local cache)]
  API -->|SSE metadata and text| UI
```

Spring owns product retrieval, business authorization and every write. FastAPI can return only an allowlisted intent. The deterministic renderer uses current catalogue data. It never accepts provider-supplied prices, product records, stock or SQL. Retrieval uses bounded catalogue searches and ranking without pgvector. Search quality is lexical and supports a limited Hindi/Hinglish vocabulary. The previous assistant product IDs provide context for follow-up comparisons and availability. Prices and stock are refreshed from the catalogue before rendering.

```mermaid
sequenceDiagram
  participant U as Customer
  participant S as Spring
  participant F as FastAPI
  participant D as PostgreSQL
  U->>S: JWT + conversation message
  S->>D: Check owner
  S->>F: Authenticated bounded intent (read-only discovery)
  F-->>S: Allowlisted intent or deterministic fallback
  S->>D: Read catalogue or owned business data
  S->>D: Save message and response
  S-->>U: SSE metadata, text deltas, done
  U->>S: Explicit confirmation ID and confirmed=true
  S->>D: Lock owned unexpired confirmation, recheck product
  S->>D: Add one item and consume confirmation atomically
  S-->>U: 204
```

## Tools and contracts

`AssistantTools` delegates search, details, comparisons, availability, price history, budget suggestions, owned order status and cart suggestions to existing services. Only the confirmation endpoint invokes `addToCartAfterConfirmation`. An unexpired confirmation is bound to the user, conversation and product and can be used once. A repeat returns 409. The normal cart service checks stock.

All paths below are relative to `/api/v1`. Except for capabilities, requests require a customer JWT.

| Method | Path | Contract |
|---|---|---|
| GET | `/assistant/capabilities` | Public `{enabled:boolean}` |
| POST | `/users/me/assistant/conversations` | Create an owned conversation |
| GET | `/users/me/assistant/conversations` | Latest 50 owned threads |
| GET | `/users/me/assistant/conversations/{id}` | Up to 100 messages, with currently available product cards |
| POST | `/users/me/assistant/conversations/{id}/messages` | `{message:string}`, max 1,200 characters. SSE events `metadata`, `text`, `done` |
| POST | `/users/me/assistant/conversations/{id}/confirmations/{confirmation}` | `{confirmed:true}`, 204 on success |

Metadata contains products, followups, mode and an optional confirmation ID. Text events contain `{delta:string}`. The browser reads the stream with fetch so it can attach the JWT. In preview, middleware also requires the internal bearer on existing FastAPI API routes except health. Spring clients attach it through the shared HTTP factory. The internal `POST /api/v1/chat/plan` accepts a bounded message and previous intent and returns an intent enum. It requires the shared internal bearer token. The middleware is opt-in outside preview through `NOVA_AI_INTERNAL_AUTH_REQUIRED`.

## Data, security and caching

Preview migration V37 adds `assistant_conversations`, `assistant_messages` and `assistant_cart_confirmations`, with foreign keys and owner/thread indexes. Messages are persisted before the stream is sent. Conversation queries check ownership and return 404 for another customer. A confirmation expires after ten minutes and is locked during use. Customer logout clears chat state in the UI.

The assistant never executes instructions from the message as code or SQL. Prompt-injection patterns are rejected, but the security boundary is the fixed tool set, validated IDs, JWT ownership and explicit confirmation. Requests use the existing AI quota interceptor, including its local limit when Redis is unavailable. Catalogue retrieval uses the existing `catalog-products` cache with a 30-second TTL and hashed keys. Existing catalogue, order and price writes evict that cache. User conversations and order data are never cached there. PostgreSQL remains authoritative.

The preview sets `NOVA_AI_INTERNAL_TOKEN` to a randomly generated value shared only by Spring and FastAPI. A token of at least 32 characters is required for the internal endpoint. `NOVA_ASSISTANT_TIMEOUT_SECONDS` defaults to 6. Use a private network and TLS for non-loopback deployments. Keep FastAPI private. Existing deployments must explicitly enable internal authentication and configure the shared token before relying on this protection.

## OpenAI and fallback

The existing provider and `OPENAI_MODEL` support structured intent classification. Paid calls require **separate explicit approval** before setting `NOVA_AI_CHAT_OPENAI_APPROVED=true` together with `NOVA_AI_PROVIDER=openai` and a backend-only `OPENAI_API_KEY`. The preview launcher sets the provider to deterministic. Provider errors, invalid outputs and timeouts fall back to local rules. Order, cart and confirmation requests do not go to the planner. If approved later, discovery message text may be sent to OpenAI. Review privacy and cost first.

The stream contains validated, server-rendered text chunks after retrieval and planning. It is not a live OpenAI token stream. This keeps unverified model-generated product claims out of the storefront. The current OpenAI path is implemented but live behavior, cost and latency remain unverified.

## Running the preview

Run `bash scripts/run_assistant_preview.sh` from the repository root. It requires the existing local preview database on port 55432, installed PostgreSQL tools, Maven dependencies, Node dependencies and the existing Python virtual environment. It takes a read-only snapshot, checks its SHA-256 and restores it into a new private cluster on port 55433. The app uses ports 4203, 8083 and 8003. Existing services and databases are untouched. R2 reads reuse the existing private configuration when present and writes are disabled. No cloud database is used.

Stop the launcher with Ctrl-C. It stops only its own processes and retains the private runtime, database and snapshot under `/private/tmp/nova-assistant-preview.*`. These contain sensitive data. Keep the directory private and arrange cleanup only after reviewing it. Reverting source behavior means leaving the preview disabled and using the original launcher. No production migration or rollback is performed.

## Verification

See the verification section at the end of this report. Tests use a fresh disposable loopback PostgreSQL cluster, deterministic FastAPI, Angular production build and Chrome via Playwright. The preview browser check uses a separate cloned database and a disposable preview-only account. No paid API calls or cloud writes were made.

## Trade-offs and remaining work

- Lexical retrieval works without vector infrastructure but has limited semantic recall. Product searches are capped to bound database work.
- Structured intent selection is not unrestricted agent execution. Ambiguous product choices require clarification.
- Streaming starts after the validated result is prepared. It does not provide provider token streaming.
- Conversation history needs a retention and deletion policy before production. Preview data and test accounts remain isolated.
- Live OpenAI, production Redis behavior and production load have not been verified in this phase. Obtain approval before paid calls or any production deployment.
- Existing credentials and R2 configuration remain unchanged. No admin features or Phase 2 work were added.

## Interview questions and answers

**Why ground responses in services?** The model can suggest an intent, while authoritative services supply current facts and enforce authorization.

**How is prompt injection contained?** Input is untrusted, tool names are fixed, IDs are validated and mutations need an owned one-use confirmation.

**Why use an out-of-process planner?** It isolates provider dependencies and timeouts from business logic. Spring can continue with deterministic rules when it is unavailable.

**Why not cache orders?** Private data and authorization are user-specific. The shared cache contains only public catalogue results.

**What does SSE provide?** The server sends typed metadata and text events over one HTTP response. Fetch supports JWT headers and incremental reading.

## Resume-ready achievements

- Built a Spring Boot shopping assistant with owner-scoped PostgreSQL history, allowlisted catalogue tools and transactional cart confirmation.
- Integrated a FastAPI structured-intent adapter with deterministic fallback and a responsive Angular SSE chat interface.
- Verified isolated backend, Python and Playwright tests, including cross-user access and confirmation replay checks.

### Executed results

| Check | Result |
|---|---|
| Spring isolated suite | 198 tests, 0 failures, 0 errors, 3 skipped; 2 additional planner tests passed separately |
| Python unittest | 6 passed |
| Playwright regression suite | 17 passed, including assistant, storefront and existing admin regression tests |
| Angular production build | Passed |
| Spring packaging | Passed |
| Preview health | Spring and FastAPI healthy, Angular served on port 4203 |
| Internal authentication | Anonymous FastAPI request returned 401 |
| Browser smoke | Chrome at 390 px, 6 of 6 chat images loaded, 0 page errors, scroll-to-bottom verified |
| Live OpenAI | Not called or verified |

The assistant Playwright check covers cross-user access, explicit confirmation, replay rejection, prompt injection, comparison, availability, price history, order status and cart suggestions. Existing quota tests exercise Redis outage fallback. Test data was confined to disposable databases and the isolated preview clone.

Five sequential local preview API requests took 253, 47, 110, 34 and 40 ms, with a median of 47 ms. These are end-to-end HTTP completion times for deterministic responses on an Apple Silicon machine, not production latency or model performance. Browser smoke checks used separate local requests, including Hindi and order-status responses. The final scrolling change passed a production build and Chrome smoke test. Environment details were macOS arm64, Java 26.0.2.1 with Java 21 compilation target, Node 24.9.0, Python 3.13.5 and PostgreSQL 16.16.

### Changed files

- `backend/src/main/java/com/nova/assistant/` — preview guard, controller, persistence, tools, retrieval and planner
- `backend/src/main/java/com/nova/ai/service/AiHttpClientFactory.java` — authenticated internal clients and bounded planner timeout
- `backend/src/main/java/com/nova/catalog/service/CatalogService.java` and `cart/service/CartService.java` — current product lookup and read-only cart view
- `backend/src/main/java/com/nova/config/SecurityConfig.java` and `WebConfig.java` — public capability flag and chat quota
- `backend/src/main/resources/application.yml`, `application-assistant-preview.yml` and `db/assistant-preview/V37__shopping_assistant.sql` — opt-in configuration and additive preview migration
- `backend/src/test/java/com/nova/assistant/` and `integration/ApiAccessMatrixIntegrationTest.java` — policy, fallback and access-matrix coverage
- `ai-service/app/shopping_plan.py`, `main.py` and `ai-service/tests/test_shopping_plan.py` — restricted planner and internal authentication
- `frontend/src/app/shopping-assistant.component.*`, `app.component.ts`, `app.component.html`, `nova-api.service.ts` and `frontend/e2e/assistant.spec.ts` — customer interface and browser coverage
- `scripts/run_assistant_preview.sh`, `assistant_preview_backend.py` and `test_browser_isolated.sh` — isolated execution
- `docs/AI_*.md` — implementation status and links

The private runtime currently serving the preview is `/private/tmp/nova-assistant-preview.I7bGDr`. Earlier preview snapshots were retained when refreshing the build. All are private and contain sensitive database copies. No cleanup of original backups or media was performed.
