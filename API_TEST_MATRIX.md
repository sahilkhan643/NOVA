# API test matrix

The baseline inventory contains 126 mappings. The isolated runtime discovers 128 application mappings after additions. The dynamic test sends an anonymous request to every discovered mapping and an empty JSON body for write methods. Protected routes must return 401 or 403. Public routes must avoid 5xx. This check does not prove valid input behavior.

The last column identifies additional focused evidence. A dash means a valid, owned workflow and its database effects still need dedicated coverage. Mocked mail and R2 tests do not establish live provider connectivity. Browser API checks use the isolated FastAPI deterministic provider.

| Method | Path | Anonymous and missing input | Additional evidence |
|---|---|---|---|
| GET | `/api/v1/users/me/addresses` | Runtime matrix | — |
| POST | `/api/v1/users/me/addresses` | Runtime matrix | Database-backed address creation |
| PATCH | `/api/v1/users/me/addresses/{addressId}` | Runtime matrix | — |
| DELETE | `/api/v1/users/me/addresses/{addressId}` | Runtime matrix | Ownership and deletion |
| POST | `/api/v1/ai/advisor/recommendations` | Runtime matrix | Deterministic FastAPI workflow |
| POST | `/api/v1/comparison/verdict` | Runtime matrix | Deterministic FastAPI workflow |
| POST | `/api/v1/orders/{orderId}/support` | Runtime matrix | Deterministic FastAPI workflow |
| GET | `/api/v1/products/{productId}/review-insights` | Runtime matrix | Deterministic FastAPI workflow |
| GET | `/api/v1/admin/users` | Runtime matrix | — |
| PATCH | `/api/v1/admin/users/{userId}/status` | Runtime matrix | — |
| PATCH | `/api/v1/admin/users/{userId}/role` | Runtime matrix | — |
| POST | `/api/v1/auth/register` | Runtime matrix | Registration, duplicate and mail tests |
| POST | `/api/v1/auth/email-verification/request` | Runtime matrix | — |
| POST | `/api/v1/auth/email-verification/confirm` | Runtime matrix | Isolated mail service test |
| POST | `/api/v1/auth/password-reset/request` | Runtime matrix | — |
| POST | `/api/v1/auth/password-reset/confirm` | Runtime matrix | Isolated mail service test |
| POST | `/api/v1/auth/login` | Runtime matrix | Security workflow and browser admin login |
| POST | `/api/v1/auth/refresh` | Runtime matrix | Refresh rotation and revocation |
| POST | `/api/v1/auth/logout` | Runtime matrix | Logout and revocation |
| GET | `/api/v1/users/me` | Runtime matrix | — |
| GET | `/api/v1/users/me/profile` | Runtime matrix | — |
| PATCH | `/api/v1/users/me/profile` | Runtime matrix | Database-backed profile update |
| GET | `/api/v1/admin/beauty-import/batches` | Runtime matrix | — |
| POST | `/api/v1/admin/beauty-import/batches` | Runtime matrix | — |
| GET | `/api/v1/admin/beauty-import/batches/{batchId}/items` | Runtime matrix | — |
| POST | `/api/v1/admin/beauty-import/batches/{batchId}/items/{itemId}/approve` | Runtime matrix | — |
| POST | `/api/v1/admin/beauty-import/batches/{batchId}/items/{itemId}/reject` | Runtime matrix | — |
| POST | `/api/v1/budgets` | Runtime matrix | Budget persistence and ownership |
| GET | `/api/v1/budgets` | Runtime matrix | — |
| GET | `/api/v1/budgets/{budgetId}` | Runtime matrix | — |
| PATCH | `/api/v1/budgets/{budgetId}` | Runtime matrix | — |
| DELETE | `/api/v1/budgets/{budgetId}` | Runtime matrix | — |
| POST | `/api/v1/budgets/{budgetId}/items` | Runtime matrix | Database-backed budget item |
| DELETE | `/api/v1/budgets/{budgetId}/items/{itemId}` | Runtime matrix | — |
| GET | `/api/v1/budgets/{budgetId}/suggestions` | Runtime matrix | — |
| GET | `/api/v1/cart` | Runtime matrix | — |
| POST | `/api/v1/cart/items` | Runtime matrix | — |
| PATCH | `/api/v1/cart/items/{itemId}` | Runtime matrix | — |
| DELETE | `/api/v1/cart/items/{itemId}` | Runtime matrix | — |
| GET | `/api/v1/admin/dashboard/summary` | Runtime matrix | Admin page smoke test, full metric reconciliation pending |
| GET | `/api/v1/products` | Runtime matrix | — |
| GET | `/api/v1/products/suggestions` | Runtime matrix | — |
| GET | `/api/v1/products/{slug}` | Runtime matrix | — |
| GET | `/api/v1/categories` | Runtime matrix | — |
| GET | `/api/v1/brands` | Runtime matrix | — |
| GET | `/api/v1/admin/categories` | Runtime matrix | — |
| POST | `/api/v1/admin/categories` | Runtime matrix | — |
| PATCH | `/api/v1/admin/categories/{categoryId}` | Runtime matrix | — |
| PATCH | `/api/v1/admin/categories/{categoryId}/status` | Runtime matrix | — |
| GET | `/api/v1/admin/brands` | Runtime matrix | — |
| POST | `/api/v1/admin/brands` | Runtime matrix | — |
| PATCH | `/api/v1/admin/brands/{brandId}` | Runtime matrix | — |
| PATCH | `/api/v1/admin/brands/{brandId}/status` | Runtime matrix | — |
| GET | `/api/v1/admin/products` | Runtime matrix | — |
| POST | `/api/v1/admin/products` | Runtime matrix | Create and duplicate conflict |
| PATCH | `/api/v1/admin/products/{productId}` | Runtime matrix | — |
| PATCH | `/api/v1/admin/products/{productId}/status` | Runtime matrix | — |
| GET | `/api/v1/health` | Runtime matrix | — |
| GET | `/api/v1/admin/media/storage-usage` | Runtime matrix | — |
| GET | `/api/v1/admin/media/pending` | Runtime matrix | — |
| POST | `/api/v1/admin/media/{assetType}/{ownerKey}` | Runtime matrix | — |
| PATCH | `/api/v1/admin/media/{assetId}/status` | Runtime matrix | — |
| DELETE | `/api/v1/admin/media/{assetId}` | Runtime matrix | — |
| GET | `/api/v1/users/me/documents` | Runtime matrix | — |
| POST | `/api/v1/users/me/documents` | Runtime matrix | — |
| GET | `/api/v1/users/me/documents/{documentId}/download` | Runtime matrix | — |
| DELETE | `/api/v1/users/me/documents/{documentId}` | Runtime matrix | — |
| POST | `/api/v1/admin/products/{productId}/image` | Runtime matrix | — |
| PATCH | `/api/v1/admin/products/{productId}/image/status` | Runtime matrix | — |
| PATCH | `/api/v1/admin/products/{productId}/image/moderation` | Runtime matrix | — |
| DELETE | `/api/v1/admin/products/{productId}/image` | Runtime matrix | — |
| GET | `/api/v1/storefront/campaigns` | Runtime matrix | — |
| GET | `/api/v1/admin/orders` | Runtime matrix | — |
| PATCH | `/api/v1/admin/orders/{orderId}/status` | Runtime matrix | — |
| POST | `/api/v1/orders` | Runtime matrix | Order, stock and concurrency tests |
| GET | `/api/v1/orders` | Runtime matrix | — |
| GET | `/api/v1/orders/{orderId}` | Runtime matrix | — |
| GET | `/api/v1/orders/{orderId}/receipt` | Runtime matrix | — |
| POST | `/api/v1/orders/{orderId}/cancel` | Runtime matrix | — |
| GET | `/api/v1/notifications` | Runtime matrix | — |
| PATCH | `/api/v1/notifications/{notificationId}/read` | Runtime matrix | — |
| PATCH | `/api/v1/notifications/read-all` | Runtime matrix | — |
| GET | `/api/v1/products/{productId}/price-history` | Runtime matrix | — |
| POST | `/api/v1/admin/products/{productId}/price-observations` | Runtime matrix | — |
| POST | `/api/v1/price-alerts` | Runtime matrix | Database-backed alert creation |
| GET | `/api/v1/price-alerts` | Runtime matrix | — |
| PATCH | `/api/v1/price-alerts/{alertId}` | Runtime matrix | — |
| DELETE | `/api/v1/price-alerts/{alertId}` | Runtime matrix | — |
| GET | `/api/v1/recommendations/for-you` | Runtime matrix | Browser API smoke |
| GET | `/api/v1/products/{productId}/reviews` | Runtime matrix | — |
| POST | `/api/v1/products/{productId}/reviews` | Runtime matrix | Purchase requirement and duplicate check |
| POST | `/api/v1/products/{productId}/reviews/{reviewId}/images` | Runtime matrix | — |
| POST | `/api/v1/products/{productId}/reviews/{reviewId}/helpful` | Runtime matrix | — |
| DELETE | `/api/v1/products/{productId}/reviews/{reviewId}/helpful` | Runtime matrix | — |
| POST | `/api/v1/products/{productId}/reviews/{reviewId}/reports` | Runtime matrix | — |
| GET | `/api/v1/admin/reviews/pending` | Runtime matrix | — |
| POST | `/api/v1/admin/reviews/{reviewId}/{decision}` | Runtime matrix | Admin approval and database status |
| GET | `/api/v1/admin/review-reports/pending` | Runtime matrix | — |
| POST | `/api/v1/admin/review-reports/{reportId}/{decision}` | Runtime matrix | — |
| GET | `/api/v1/referrals/me` | Runtime matrix | Browser API smoke |
| GET | `/api/v1/rewards` | Runtime matrix | Browser API smoke |
| GET | `/api/v1/admin/social/message-reports` | Runtime matrix | — |
| POST | `/api/v1/admin/social/message-reports/{reportId}/{decision}` | Runtime matrix | — |
| POST | `/api/v1/comparison/shares` | Runtime matrix | Create and revoke in browser API test |
| GET | `/api/v1/comparison/shares` | Runtime matrix | — |
| GET | `/api/v1/comparison/shares/{token}` | Runtime matrix | Public share and revoked link |
| DELETE | `/api/v1/comparison/shares/{shareId}` | Runtime matrix | Revoke in browser API test |
| POST | `/api/v1/social/groups` | Runtime matrix | Private group and ownership |
| GET | `/api/v1/social/groups` | Runtime matrix | — |
| GET | `/api/v1/social/groups/{groupId}` | Runtime matrix | — |
| POST | `/api/v1/social/groups/{groupId}/invites` | Runtime matrix | — |
| DELETE | `/api/v1/social/groups/{groupId}/invites/{inviteId}` | Runtime matrix | — |
| POST | `/api/v1/social/invites/{token}/accept` | Runtime matrix | — |
| POST | `/api/v1/social/groups/{groupId}/messages` | Runtime matrix | — |
| POST | `/api/v1/social/groups/{groupId}/messages/{messageId}/reports` | Runtime matrix | — |
| GET | `/api/v1/social/blocks` | Runtime matrix | — |
| POST | `/api/v1/social/blocks/{blockedUserId}` | Runtime matrix | — |
| DELETE | `/api/v1/social/blocks/{blockedUserId}` | Runtime matrix | — |
| POST | `/api/v1/social/groups/{groupId}/products` | Runtime matrix | — |
| DELETE | `/api/v1/social/groups/{groupId}/products/{productId}` | Runtime matrix | — |
| DELETE | `/api/v1/social/groups/{groupId}/members/me` | Runtime matrix | — |
| DELETE | `/api/v1/social/groups/{groupId}/members/{memberId}` | Runtime matrix | — |
| DELETE | `/api/v1/social/groups/{groupId}` | Runtime matrix | — |
| GET | `/api/v1/wishlist` | Runtime matrix | Browser reload and API persistence |
| PUT | `/api/v1/wishlist/{productId}` | Runtime matrix | Browser save and CORS preflight |
| DELETE | `/api/v1/wishlist/{productId}` | Runtime matrix | Browser removal and reload |
| GET | `/api/v1/health/ready` | Runtime matrix | Browser API readiness check |


## Running the checks

Run `bash scripts/test_backend_isolated.sh` for the dynamic matrix, isolated PostgreSQL workflows and unit tests. Run `bash scripts/test_browser_isolated.sh` for Chrome or Playwright Chromium, Spring Boot, PostgreSQL and deterministic FastAPI. The browser test creates only disposable accounts and data.

The original audit inventory is retained for traceability. Update this table when mappings change. Runtime discovery checks new mappings automatically. Full valid, boundary, duplicate and ownership tests for every route remain incomplete, especially moderation reports, invitations, private documents and all admin CRUD variants.
