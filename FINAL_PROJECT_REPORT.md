# NOVA final project report

Verification date 16 December 2026. See [PROJECT_FIX_REPORT.md](PROJECT_FIX_REPORT.md) for the issue-by-issue record, [API_TEST_MATRIX.md](API_TEST_MATRIX.md) for route coverage, [SECURITY_REPORT.md](SECURITY_REPORT.md) for controls and [PERFORMANCE_REPORT.md](PERFORMANCE_REPORT.md) for measurements.

## Outcome and scope

The critical cancellation race and insecure signing-key fallback were addressed and tested in isolated PostgreSQL. Wishlist CORS, error handling, migration validation and the narrow admin header were repaired. Cache bounds, AI quotas, API documentation, correlation IDs, CI configuration and automated tests were added or improved. Existing design and applied Flyway migrations were preserved. No production data, cloud objects or live credentials were modified. No changes were committed, pushed or deployed.

## Verification results

- Backend isolated suite — 161 tests reported, zero failures or errors, one opt-in live Redis test skipped. Fresh PostgreSQL migrations completed.
- Browser and API suite — 11 of 11 passed with isolated PostgreSQL, Spring Boot, Angular and deterministic FastAPI. Includes wishlist persistence, admin login, responsive route checks at seven widths, readiness, and selected AI, sharing and order API flows.
- Angular development and production builds passed. Python provider tests passed 2 of 2 without external calls.
- JaCoCo reports 1,564 of 3,458 lines covered (45.2%) and 344 of 1,529 branches covered (22.5%). Coverage is incomplete and does not establish correctness for every route.
- npm audit reported zero findings after targeted dependency overrides. The Maven OSV scan reported no findings for 206 coordinates at the time of the scan.

## Feature assessment

| Feature | Current state | Recommendation and requirements |
|---|---|---|
| Wallet | Unavailable message, no wallet ledger or balance service | Optional for this portfolio. Keep the notice. A future implementation needs an auditable ledger, reconciliation and authenticated transaction APIs. |
| Payments | No payment provider or stored payment methods | Keep unavailable. A future provider integration needs tokenized methods, verified webhooks and idempotent payment state. Never store raw card details. |
| Coupons | Availability notice, no campaign service | Optional. Add campaign, redemption and eligibility records and server-side validation if approved. |
| Membership | Free account label and unavailable plan notice | Keep the free label. Paid plans need entitlement, plan and lifecycle records and APIs. |
| Returns and refunds | No return or refund processing | Keep the notice. A future workflow needs eligibility, return requests, approvals and provider settlement records. |
| AI | Advisor, comparison and review services exist. Deterministic mode supports local verification. Advisor has a local fallback | Hosted provider quality and costs remain unverified. Review and order support depend on service availability. |
| Social shopping | Group and sharing endpoints exist, with ownership and moderation controls | Core isolated workflows are covered in part. Extend multi-user and browser coverage. |
| Recommendations | Catalogue and account signals feed recommendation endpoints | Personalized endpoint smoke checks do not establish recommendation quality. Evaluate with representative user histories. |
| Rewards and referrals | Recorded activity and referral codes are exposed | Verify qualification and reversal across complete order lifecycles before production use. |
| Budget and price tracking | Budget and price-alert persistence and ownership have isolated tests | Extend scheduling, notification delivery and edge-case tests. |

## Scores

These are engineering judgments using the audit's 40 points for working behavior, 25 for failure handling and security, 20 for automated evidence, and 15 for maintainability and deployment. Component scores are shown for transparency. They are not certifications.

| Area | Baseline | Behavior | Failure/security | Evidence | Maintainability | Final |
|---|---:|---:|---:|---:|---:|---:|
| Frontend | 68 | 30 | 19 | 16 | 11 | 76 |
| Backend | 65 | 34 | 22 | 17 | 12 | 85 |
| Database | 70 | 34 | 20 | 15 | 12 | 81 |
| Security | 54 | 31 | 20 | 16 | 11 | 78 |
| Performance | 61 | 27 | 17 | 12 | 11 | 67 |
| UI/UX | 64 | 30 | 18 | 14 | 11 | 73 |
| Code quality | 58 | 28 | 18 | 13 | 11 | 70 |
| Automated testing | 42 | 31 | 20 | 17 | 11 | 79 |
| Scalability | 49 | 26 | 16 | 10 | 10 | 62 |
| Production readiness | 43 | 24 | 14 | 11 | 9 | 58 |
| SDE/SWE internship readiness | 70 | 34 | 20 | 17 | 12 | 83 |

## Remaining work

- Continue extracting storefront state and styles from the large root component. Admin routes now lazy-load their existing components.
- Expand valid, invalid, ownership, boundary and concurrent tests for every individual API mapping. The matrix records route-level access checks and selected business workflows, with gaps called out.
- Complete visual and accessibility review of every form, modal and navigation flow. Width checks cover the tested pages and breakpoints.
- Run approved isolated live R2 and Upstash tests, and verify deployment-specific Supabase, TLS, monitoring, backups and recovery before release. Live R2 lifecycle and private-document access checks and an orphan-object inventory remain pending. No existing storage objects were listed for deletion or removed.
- Measure representative sustained load and review optional trigram indexes before any deployment.
- Run the configured CI pipeline on the hosting service and review its results.
