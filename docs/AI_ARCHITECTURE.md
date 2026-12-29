# NOVA AI architecture

## Current boundaries

Angular uses `frontend/src/app/nova-api.service.ts` to call Spring Boot. Spring Security in `backend/src/main/java/com/nova/config/SecurityConfig.java` owns customer and admin authorization. Spring reads authoritative catalogue and account data through PostgreSQL repositories. AI clients in `backend/src/main/java/com/nova/ai/service/` send bounded candidate data to FastAPI.

FastAPI in `ai-service/app/main.py` implements deterministic advisor, budget, comparison, review and order-support responses. `ai-service/app/openai_provider.py` optionally calls the OpenAI Responses API with structured output, a local request limit and a timeout. Provider failure returns control to deterministic logic. Spring also validates advisor IDs against its candidates and provides a fallback.

The original deployment has no internal authentication middleware. Phase 1 adds opt-in internal authentication, enabled in the isolated preview. Keep FastAPI private. Spring's `WebConfig.java` applies an AI quota to selected routes; direct access to FastAPI bypasses that layer.

## Proposed boundaries

```mermaid
flowchart LR
  UI[Angular] --> API[Spring Boot / JWT and ownership]
  API --> Tools[Allowlisted catalogue and shopping tools]
  Tools --> DB[(PostgreSQL)]
  API -->|Authenticated internal request| AI[Private FastAPI]
  AI -. Optional approved provider .-> LLM[OpenAI]
  API --> Cache[(Redis or bounded local cache)]
```

Spring will resolve product IDs, prices, stock and visibility from authoritative data. Model output is untrusted. Cart changes require explicit customer confirmation through the existing cart API. Catalogue and review text are data, never tool instructions. Conversations and personalized results must be isolated by owner.

Start retrieval behind an interface with deterministic local similarity for small catalogues. Add embeddings and pgvector only after verifying availability, reviewing privacy and approving the relevant migration. Do not change R2 media permissions or upload existing images. The existing admin panel remains unchanged. Operational metrics belong in logs and test reports.

## Phase 1 preview

The implemented assistant boundaries, internal authentication and request sequence are documented in [AI_PHASE1_IMPLEMENTATION.md](AI_PHASE1_IMPLEMENTATION.md). The existing production configuration remains unchanged.
