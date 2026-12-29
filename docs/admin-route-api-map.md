# NOVA admin route and API map

This map describes the current checkout, not the full target route list in the NOVA Admin 2.0 brief. The Angular admin shell uses the existing Spring API and PostgreSQL-backed records. An admin route is not considered implemented merely because an unknown URL redirects to the dashboard.

Base API path: `/api/v1`. All `/admin/**` endpoints require an authenticated account with the `ADMIN` role. The client route guard improves navigation; the backend remains the authorization boundary.

## Implemented routes

| Frontend route | Page and working flows | Backend API used |
| --- | --- | --- |
| `/admin/login` | Admin sign-in; non-admin sessions cannot enter protected routes | `POST /auth/login`; `POST /auth/refresh`; `POST /auth/logout` |
| `/admin/dashboard` | Catalogue, open-order, low-stock, review, report, and image moderation summaries; links to operational pages | Loads the admin APIs listed below to calculate the current summary; there is no separate analytics aggregate API |
| `/admin/products` | Search/filter products; create/edit listing; stock and visibility controls; upload and review product images with provenance and rights attestation | `GET/POST /admin/products`; `PATCH /admin/products/{productId}`; `PATCH /admin/products/{productId}/status`; `POST /admin/products/{productId}/image`; `PATCH /admin/products/{productId}/image/moderation`; `PATCH /admin/products/{productId}/image/status` |
| `/admin/categories` | Create/edit and activate/deactivate categories and brands; category parent selection | `GET/POST /admin/categories`; `PATCH /admin/categories/{categoryId}`; `PATCH /admin/categories/{categoryId}/status`; corresponding `/admin/brands` endpoints |
| `/admin/pricing` | Record a sourced price observation; API updates current catalogue price and checks customer alerts | `POST /admin/products/{productId}/price-observations` |
| `/admin/orders` | Search/filter no-payment order records and advance allowed statuses | `GET /admin/orders`; `PATCH /admin/orders/{orderId}/status` |
| `/admin/accounts` | Search/filter accounts and change account status or ADMIN role, subject to backend self/final-admin protections | `GET /admin/users`; `PATCH /admin/users/{userId}/status`; `PATCH /admin/users/{userId}/role` |
| `/admin/reviews` | Approve/reject pending customer reviews | `GET /admin/reviews/pending`; `POST /admin/reviews/{reviewId}/{APPROVED\|REJECTED}` |
| `/admin/review-reports` | Dismiss a report or remove the reported review | `GET /admin/review-reports/pending`; `POST /admin/review-reports/{reportId}/{DISMISS\|REMOVE_REVIEW}` |
| `/admin/group-safety` | Dismiss a group-message report or remove the reported message | `GET /admin/social/message-reports`; `POST /admin/social/message-reports/{reportId}/{DISMISS\|REMOVE_MESSAGE}` |

The shared shell provides the collapsible/mobile navigation, global search across loaded admin records, alerts, breadcrumbs, profile/logout, theme preference, and storefront return action. Product image approval and price observation are distinct from product listing visibility and current catalogue price.

## Not implemented from the brief

These modules need their own data model, persistence, API authorization, page workflows, and customer-facing integration before being presented as functional controls:

- Inventory ledger, batches/expiry, reservations, stock transfers, warehouse and dark-store operations.
- Supplier records, purchase orders, goods receiving, procurement analytics.
- Picking/packing and delivery partners, tracking, service zones, PIN-code serviceability, returns/replacements, refunds.
- CMS banners/content, collections/tags, coupons/promotions, marketing campaigns and configurable notification templates.
- Customer event tracking, business analytics, data science workbench, datasets, model training/versioning/monitoring, forecasting and AI configuration.
- Support ticket management, employee administration, granular roles/permissions, audit logs, and system-wide reports/settings.
- Separate forgot/reset admin password pages, live-activity and profile pages, product details/variants/analytics, bulk import/export, and order lifecycle sub-pages.

Existing customer APIs for groups, reviews, rewards, search, carts and orders do not imply the existence of admin management APIs for those domains. No payment gateway, payment settlement, or automated monetary refund is part of this project brief.

## Phased follow-up

The pasted brief lists phases 0–12. Route/API audit plus a first working route shell has been recorded in this checkout. Further phases should be added one backed module at a time: inventory/procurement and delivery first require schema/API design; CMS/promotions, event analytics/BI, data-science tooling, support, and granular RBAC/audit follow as separate deliverables. Do not create empty routes that imply those operations work.
