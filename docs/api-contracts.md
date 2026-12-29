# API contracts

Base path: `/api/v1`. JSON responses use resource DTOs. List results return a page object with `content`, `page`, `size`, `totalElements`, and `totalPages`.

## Implemented

- `GET /health` - API status.
- `POST /auth/register` - customer account creation; returns a `session` when email verification is disabled, otherwise queues verification mail and returns `emailVerificationRequired`. Optional `referralCode` attaches a new account to one referrer. `POST /auth/login` returns the signed access/refresh session.
- Sign-in is throttled to 5 failed attempts per email/IP pair and 50 per IP in a 15-minute window; email-verification and password-reset requests share a 10-per-IP window (per API process).
- `POST /auth/refresh` - rotate a one-time refresh token and issue a new access/refresh pair.
- `POST /auth/logout` - revoke the refresh token and, when supplied, the current access token immediately. `POST /auth/email-verification/request|confirm` and `POST /auth/password-reset/request|confirm` use generic request responses plus one-use expiring tokens; email actions require SMTP configuration.
- `GET /users/me` - current authenticated customer profile.
- `GET /users/me/profile` and `PATCH /users/me/profile` - private display-name, phone, locale, and up to six declared shopping-category interests.
- `GET /users/me/addresses`, `POST /users/me/addresses`, `PATCH /users/me/addresses/{id}`, `DELETE /users/me/addresses/{id}` - owned delivery address book with a default-address rule.
- `GET /products?q=&category=&sort=&page=&size=` - active demo catalogue, search and pagination.
- `GET /products/{slug}` - product detail by slug.
- Public product links use `/?product={slug}` and open the matching detail; the browser share sheet is used when available, with a clipboard fallback.
- `GET /categories` - active catalogue categories.
- `GET /brands` - active catalogue brands.
- `GET /cart` - current customer's cart and server-calculated subtotal.
- `GET /wishlist` - current customer's saved products.
- `PUT /wishlist/{productId}` and `DELETE /wishlist/{productId}` - add or remove a saved product.
- `POST /cart/items` - add catalogue item by product ID and quantity.
- `PATCH /cart/items/{itemId}` and `DELETE /cart/items/{itemId}` - change or remove an owned cart line.
- `POST /orders` - create a no-payment order record from the authenticated cart and a delivery address. Requires an `Idempotency-Key` header.
- `GET /orders` - current customer's order history.
- `GET /orders/{orderId}/receipt` - owner-only printable receipt reconstructed from the immutable order items and delivery-address snapshots; it explicitly states that payment was not processed and excluded charges were not calculated.
- `POST /orders/{orderId}/cancel` - cancel a placed order and return its quantities to stock.
- `GET /admin/orders` and `PATCH /admin/orders/{orderId}/status` - list the latest 200 order records and advance/cancel through allowed status transitions; customer inbox notifications are created.
- `POST /orders/{orderId}/support` - grounded order answer using only the authenticated customer's order facts; supported questions can use OpenAI when configured, while delivery/payment questions remain flagged for human support.
- `GET /products/{productId}/reviews?page=&size=` - paginated approved reviews only.
- `GET /products/{productId}/review-insights` - deterministic rating/aspect counts plus a short summary of up to 100 approved reviews; OpenAI can draft themes when configured, with sample-size disclosure.
- `POST /products/{productId}/reviews` - submit one review after a non-cancelled order; new reviews are pending moderation.
- `POST|DELETE /products/{productId}/reviews/{reviewId}/helpful` - add or remove the signed-in customer's helpful vote on an approved review.
- `POST /products/{productId}/reviews/{reviewId}/reports` - submit one moderation report per customer and approved review.
- `GET /admin/reviews/pending?page=&size=` and `POST /admin/reviews/{reviewId}/{APPROVED|REJECTED}` - admin-only moderation.
- `GET /admin/review-reports/pending?page=&size=` and `POST /admin/review-reports/{reportId}/{DISMISS|REMOVE_REVIEW}` - admin-only report triage.
- `POST /budgets`, `GET /budgets`, `GET /budgets/{id}`, `PATCH /budgets/{id}`, `DELETE /budgets/{id}` - customer-owned shopping budget plans.
- `POST /budgets/{id}/items` and `DELETE /budgets/{id}/items/{itemId}` - add/remove product candidates; totals use current server catalogue prices.
- `GET /budgets/{id}/suggestions` - rank up to five in-stock catalogue options that each fit the owner's remaining amount; the AI service uses OpenAI when configured, otherwise deterministic priority-word ranking. Products already in the plan are excluded.
- `GET /products/{productId}/price-history` - newest 100 sourced observations; empty until recorded.
- `POST /comparison/verdict` - compare two to four active products from the same currency using server-loaded catalogue facts; optional OpenAI explanation with deterministic fallback. `POST /comparison/shares` creates a 30-day comparison snapshot by default, `GET /comparison/shares/{token}` opens a public snapshot, `GET /comparison/shares` lists the signed-in owner’s links, and `DELETE /comparison/shares/{id}` revokes one.
- `POST /price-alerts`, `GET /price-alerts`, `PATCH /price-alerts/{id}`, `DELETE /price-alerts/{id}` - owned price targets.
- `GET /notifications`, `PATCH /notifications/{id}/read`, `PATCH /notifications/read-all` - private in-app notifications.
- `POST /admin/products/{productId}/price-observations` - record a sourced observation, update the current catalogue price, and trigger matching alerts.
- `GET /admin/products`, `POST /admin/products`, `PATCH /admin/products/{productId}`, and `PATCH /admin/products/{productId}/status` - admin product listing, creation, edits, stock adjustment, and visibility control. Price changes require a source and are recorded in price history.
- `GET /admin/categories`, `POST /admin/categories`, `PATCH /admin/categories/{categoryId}`, and `PATCH /admin/categories/{categoryId}/status` - category tree management; active products and children must be hidden before a category is deactivated.
- `GET /admin/brands`, `POST /admin/brands`, `PATCH /admin/brands/{brandId}`, and `PATCH /admin/brands/{brandId}/status` - brand catalogue management; active products must be hidden before a brand is deactivated.
- `POST /admin/products/{productId}/image` - admin-only multipart upload with `file` (JPEG, PNG, or WebP; max 5 MB), required `altText`, source type/reference, and rights attestation; uploads remain hidden in `PENDING` moderation. `PATCH /admin/products/{productId}/image/moderation` approves/rejects provenance; `PATCH /admin/products/{productId}/image/status` controls visibility after approval.
- `GET /admin/users` and `PATCH /admin/users/{userId}/status` - list recent accounts and suspend/reactivate accounts; status changes revoke active refresh tokens and invalidate access-token versions.
- `PATCH /admin/users/{userId}/role` - grant or remove ADMIN; self-role changes and removal of the final active administrator are rejected, and target sessions are revoked.
- `POST /ai/advisor/recommendations` - Spring retrieves eligible catalogue candidates; FastAPI uses OpenAI to rank/explain only eligible candidate IDs when configured, otherwise deterministic ranking is used.
- `GET /recommendations/for-you` - authenticated deterministic product ranking from declared interests and saved-list categories, with new-shopper fallback and rationale.
- `GET /rewards` - private points balance, fulfillment-based achievements, and the latest 100 points-ledger entries. `GET /referrals/me` returns the account’s shareable referral code and pending/qualified counts; optional referrer-only points are configured with `NOVA_REFERRAL_POINTS` and require a first fulfilled order.
- `GET /health` on the FastAPI service.
- `POST /api/v1/advisor/recommendations` on FastAPI - internal ranking grounded in the candidate catalogue; OpenAI is optional and deterministic fallback is retained.
- `POST /api/v1/budget/suggestions` on FastAPI - internal ranking of supplied product IDs; it cannot add candidates or change price/stock eligibility.
- `POST /api/v1/comparison/verdict` on FastAPI - internal comparison using only supplied catalogue candidates and stated priorities; recommended IDs are validated by Spring.
- `POST /api/v1/order-support/answer` on FastAPI - internal answer constrained to order snapshot fields; unsupported topics remain escalated.
- `GET /api/v1/social/groups`, `POST /api/v1/social/groups`, `GET /api/v1/social/groups/{groupId}` - private groups and member-only group details.
- `POST /api/v1/social/groups/{groupId}/invites`, `DELETE /api/v1/social/groups/{groupId}/invites/{inviteId}`, `POST /api/v1/social/invites/{token}/accept` - one-use, expiring invitation lifecycle; token hashes are stored at rest.
- `POST /api/v1/social/groups/{groupId}/messages`, `POST /api/v1/social/groups/{groupId}/products`, `DELETE /api/v1/social/groups/{groupId}/products/{productId}`, `DELETE /api/v1/social/groups/{groupId}/members/me`, `DELETE /api/v1/social/groups/{groupId}/members/{memberId}`, `DELETE /api/v1/social/groups/{groupId}` - member-only discussion, collaborative shortlist, leave/remove, and owner deletion. `PATCH /social/groups/{groupId}/notifications` updates the current member’s in-app group alert preference. Admins can review member reports; group-message posting is rate-limited per account.
- `POST /social/groups/{groupId}/messages/{messageId}/reports`, `GET /social/blocks`, `POST /social/blocks/{userId}`, and `DELETE /social/blocks/{userId}` - report group messages, hide blocked members’ messages, and manage the signed-in user's block list. Posting is limited to 20 messages per account per five minutes in each API process.
- `GET /admin/social/message-reports` and `POST /admin/social/message-reports/{reportId}/{DISMISS|REMOVE_MESSAGE}` - admin-only group-message moderation; removed messages are soft-deleted from member views.

## Planned

Visual search and automatic price polling remain unimplemented: an approved embedding model/image set and an authorized price-feed provider/credentials are not present. SMTP is optional; email verification and reset routes remain disabled until `NOVA_EMAIL_ENABLED=true` and Spring mail settings are configured. Wishlist folders and bundle budget suggestions are not implemented. Full security, performance, and WCAG reviews remain outstanding. Product identity and image rights still require human evidence and review; Cloudinary does not verify them. OpenAI is optional and its API key must remain server-side.
