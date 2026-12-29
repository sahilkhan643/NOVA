# AI feature status

| Feature | Phase 0 status | Evidence |
| --- | --- | --- |
| Advisor and comparison | Existing deterministic and optional provider code | `ai-service/app/main.py`, `backend/src/main/java/com/nova/ai/service/` |
| Budget suggestions | Existing code | `backend/src/main/java/com/nova/budget/` |
| Review intelligence | Existing code, depends on approved reviews | `backend/src/main/java/com/nova/reviews/` |
| Order support | Existing code, ownership handled by Spring | `backend/src/main/java/com/nova/ai/controller/OrderSupportController.java` |
| Profile recommendations | Existing heuristic | `backend/src/main/java/com/nova/recommendations/` |
| Price history and alerts | Existing implementation | `backend/src/main/java/com/nova/price/` |
| Conversational chat and streaming | Isolated Phase 1 preview | `backend/src/main/java/com/nova/assistant/`, `frontend/src/app/shopping-assistant.component.ts` |
| Semantic and visual retrieval | Planned for Phases 2 and 4 | No embedding pipeline identified |
| Forecasting | Planned for Phase 3, gated on genuine history | No forecasting model identified |
| Voice and visual search | Planned for Phase 4 | No complete workflow identified |
| Recipes, substitutions and budget optimization | Planned for Phase 5 | No complete workflow identified |
| Smart reorder and expanded review evaluation | Planned for Phase 6 | Existing order and review modules provide a starting point |
| Portfolio documentation and benchmarks | Planned for Phase 7 | Baseline tests in `docs/AI_TEST_REPORT.md` |

No new admin intelligence or admin pages are in scope.

Code presence is not proof of live provider operation. See `docs/AI_TEST_REPORT.md` for executed checks and limits.

Phase 1 details and verification are recorded in [AI_PHASE1_IMPLEMENTATION.md](AI_PHASE1_IMPLEMENTATION.md). Live OpenAI remains unverified.
