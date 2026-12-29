# Local administrator access

New registrations always receive the `CUSTOMER` role. Do not add an admin-registration endpoint to a public API.

To enable the review-moderation API for a local account:

1. Register the account through NOVA.
2. Run the SQL below after replacing the email with that account's email:

```sql
INSERT INTO user_roles (user_id, role_id)
SELECT u.id, r.id
FROM users u
JOIN roles r ON r.name = 'ADMIN'
WHERE lower(u.email) = lower('your-admin@example.com')
ON CONFLICT DO NOTHING;
```

3. Sign out and sign in again so the new access token contains the `ADMIN` role.

This database-only bootstrap step is intentionally manual for the local MVP; there are no default admin credentials. After signing in again, open **http://localhost:4201/admin** (or use **Account → Open admin control center** from the storefront) to manage products, categories, brands, product photos, accounts and their `ADMIN` role, reviews/reports, no-payment order statuses, or sourced prices. Role and status changes invalidate the target account's sessions. The current administrator cannot change their own role or status, and the final active administrator cannot be suspended or demoted. Image uploads accept JPEG, PNG, or WebP files up to 5 MB; add descriptive alternative text and use images you have permission to publish. Active products must be hidden before deactivating their category or brand. Price edits require a source and create a price-history observation. Configure Cloudinary server credentials in `.env` to enable product-image upload.

## Record a price observation

With an administrator access token, an authorized operator can record an observation for an active product through:

```http
POST /api/v1/admin/products/{productId}/price-observations
Authorization: Bearer <admin-access-token>
Content-Type: application/json

{"price": 1999.00, "currency": "INR", "source": "manual seller catalogue review"}
```

The backend timestamps the observation, updates the current catalogue price, and triggers matching customer alerts. Enter only a price that was actually observed, and describe its source. Automatic provider polling is not configured.
