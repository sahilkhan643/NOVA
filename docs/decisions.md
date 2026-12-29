# Decisions

| Decision | Choice | Reason |
|---|---|---|
| Initial implementation shape | Monorepo: Angular, Spring Boot, FastAPI, PostgreSQL | Matches the blueprint and keeps local startup straightforward. |
| Initial AI behavior | Deterministic ranking with evidence from provided candidates | Works without credentials and cannot invent candidate products. |
| Product images | Neutral local CSS illustrations until a verified image source is configured | Avoids implying that unverified stock art depicts the exact SKU. |
| Cart and compare in first vertical slice | Browser-local and disclosed as such | Enables discovery demo before account APIs exist. |
| Payments | Excluded | Explicit blueprint guardrail. |
