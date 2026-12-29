# NOVA AI API documentation

## Existing Spring API

Paths use the `/api/v1` prefix. Authorization follows `backend/src/main/java/com/nova/config/SecurityConfig.java`.

| Method | Path | Purpose |
| --- | --- | --- |
| POST | `/ai/advisor/recommendations` | Catalogue-grounded advisor |
| POST | `/comparison/verdict` | Compare supplied products |
| GET | `/products/{productId}/review-insights` | Approved review intelligence |
| POST | `/orders/{orderId}/support` | Customer order support |
| GET | `/recommendations/for-you` | Profile and wishlist ranking |
| GET | `/budgets/{budgetId}/suggestions` | Budget suggestions |
| GET | `/products/{productId}/price-history` | Recorded price observations |
| GET, POST | `/price-alerts` | Customer alerts |
| PATCH, DELETE | `/price-alerts/{alertId}` | Manage an owned alert |

Sources are in `backend/src/main/java/com/nova/ai/controller/`, `backend/src/main/java/com/nova/budget/controller/`, `backend/src/main/java/com/nova/price/controller/` and `backend/src/main/java/com/nova/recommendations/controller/`.

## Existing internal FastAPI

| Method | Path | Purpose |
| --- | --- | --- |
| GET | `/api/v1/health` | Service and provider status |
| POST | `/api/v1/advisor/recommendations` | Ranked candidates |
| POST | `/api/v1/budget/suggestions` | Budget options |
| POST | `/api/v1/comparison/verdict` | Comparison |
| POST | `/api/v1/review-intelligence/insights` | Review aggregates |
| POST | `/api/v1/order-support/answer` | Order answer |

Schemas are defined in `ai-service/app/main.py`. These internal routes currently lack service authentication. Restrict network access. No new chat, visual search or embedding endpoint has been implemented in Phase 0.

## Phase 1 preview assistant

See [AI_PHASE1_IMPLEMENTATION.md](AI_PHASE1_IMPLEMENTATION.md) for the authenticated conversation, streaming and confirmation contracts.
