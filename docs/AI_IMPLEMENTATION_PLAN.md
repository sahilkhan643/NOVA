# NOVA customer AI implementation plan

## Scope and approval gates

The internship-ready customer-facing prompt governs the roadmap. Preserve the existing Angular, Spring Boot, PostgreSQL and FastAPI stack and admin panel. No new admin pages, payment gateway, production infrastructure changes or unrelated redesigns.

Each phase ends with isolated tests, changed-file and API inventories, algorithm and complexity notes, limitations and a request for approval before the next phase. Never write to the original or existing preview databases, change providers, run cloud migrations, write to R2, flush Redis or make paid provider calls without separate authorization.

## Phase 0 — verified baseline

Read-only service and database identity checks are complete. Existing test suites ran in a private temporary source copy against disposable PostgreSQL, deterministic AI and local cache fallback. See `docs/AI_TEST_REPORT.md`. No application code or schema changes were made.

## Phase 1 — conversational AI and order support

Implemented in the isolated preview. See [Phase 1 implementation and verification](AI_PHASE1_IMPLEMENTATION.md). Phase 2 remains unapproved.

Secure FastAPI with an authenticated internal boundary and update Spring clients together. Add bounded owner-scoped conversations, an allowlist of read-only catalogue, cart, price and order tools, and validated product references. Require explicit customer confirmation for cart mutations through the existing API. Reuse the OpenAI provider and deterministic fallback. Implement accessible Angular chat, streaming with cancellation, follow-ups and English, Hindi and Hinglish handling. Test ownership, injection, failures, quotas and grounding.

## Phase 2 — semantic search and recommendations

Introduce storage-independent similarity using a lightweight local representation first. Combine keyword, typo and cosine scores with visibility and stock filters. Reuse profile, wishlist, cart, orders and product views. Add only missing search and recommendation outcome events with retention, indexes and privacy controls. Include cold start, similar products, personalized ranking, buy again and association rules where genuine data supports them. Evaluate on labelled fixtures using Precision@K, Recall@K and NDCG@K. Isolate personalized cache keys.

## Phase 3 — price intelligence

Reuse recorded price observations, alerts and notifications. Show actual ranges, percentage changes, provenance and wishlist tracking. Evaluate baseline forecasts on chronological holdouts using MAE and RMSE only when sufficient genuine history exists. Return an insufficient-data state otherwise. Test notification deduplication.

## Phase 4 — visual and voice search

Check Python 3.13 compatibility and evaluate a CLIP-style model in isolation before adding dependencies. Validate uploaded image bytes and size, process temporarily, version embeddings and refresh stale entries. Reuse approved media reads without uploading or migrating images. Add browser capability detection and permission handling for voice, with text fallback.

## Phase 5 — budget, recipes and substitutions

Define bounded quantity-aware optimization problems and compare greedy and dynamic programming algorithms. Document time and space complexity. Match recipe ingredients to real products, respect dietary restrictions, and confirm selections before cart changes. Revalidate stock and price in Spring.

## Phase 6 — review intelligence, comparison and reorder

Use approved review evidence and explicit missing-data states. Evaluate sentiment against labelled data when available. Compare verified product attributes and unit prices. Derive reorder intervals from genuine purchase history with rule-based fallbacks and user-controlled reminders.

## Phase 7 — verification and portfolio

Run isolated regression, security, algorithm, relevance and latency tests. Publish measured results, limitations, architecture and sequence diagrams, ER diagram, API and algorithm documentation, design decisions, interview questions and verified resume descriptions. Do not invent model accuracy or performance gains.

Any proposed migration must be additive and use the next unused Flyway version after inspection. Verify pgvector availability and obtain approval before using it. Do not alter applied migrations.
