# Storefront Management

## Implementation

The Angular admin route is `/admin/storefront`. It provides Homepage Sections, Product Placement, Category Visibility, Brand Visibility and Storefront Preview. Product creation and editing also include placement controls and a live card preview.

The customer homepage reads ordered sections from Spring Boot. Category and brand listings use the existing catalogue API. Beauty brand and product listings use published catalogue data, with existing brand artwork retained where available. Sections with no eligible products are omitted from the homepage.

New listings start as drafts. Publishing checks the active category and brand, required listing details, price source and any attached image's approval and rights. A listing without an image can use the existing placeholder. Scheduled publication is checked again when due. A failed check returns the listing to draft. Existing image storage and moderation remain in use.

## Managing sections

1. Sign in to the admin panel and open **Storefront Management**.
2. In **Homepage Sections**, create a section or edit an existing one. Choose the type, layout, limit and visibility. For a custom collection, choose manual, category or brand selection.
3. Save a manual section before assigning products. Search for a product and set its priority. The same product can be assigned to multiple sections.
4. Preview the draft before saving. Drag sections or use the arrow buttons, then select **Save order & visibility**.
5. Use **Product Placement** or the product editor to change publication status, visibility and assignments. Use the visibility tabs to hide or show category and brand navigation.

Automatic New Arrivals uses the configured publication window, defaulting to seven days. Trending combines deduplicated hourly session views and fulfilled order quantities over its configured window. Best Sellers uses fulfilled order quantities. Special Offers requires a sourced discount with an active time window. No engagement or discount values are fabricated. The current offer model supports one time window per product.

## API

All routes are under `/api/v1`. Admin routes require an ADMIN JWT.

| Method | Route | Purpose |
| --- | --- | --- |
| GET | `/storefront/homepage` | Active ordered sections and eligible products |
| GET | `/storefront/sections/{slug}/products?page=0&size=24` | Section products, limited by the section maximum |
| POST | `/storefront/products/{id}/view` | Record a UUID session view, deduplicated per hour |
| GET | `/products?category=...&brand=...&page=0&size=48` | Published catalogue with filters |
| GET | `/brands?category=...` | Visible brands with eligible products in the category tree |
| GET, PUT | `/admin/products/{id}/placements` | Read or replace placement settings |
| PATCH | `/admin/products/{id}/visibility` | Update selected visibility, status or priority fields |
| GET, POST | `/admin/homepage/sections` | List or create sections |
| PUT, DELETE | `/admin/homepage/sections/{id}` | Update or delete a custom section |
| POST | `/admin/homepage/sections/preview` | Preview a section request and optional sectionId |
| PATCH | `/admin/homepage/sections/reorder` | Reorder by the full list of IDs |
| PATCH | `/admin/homepage/sections/layout` | Atomically save ordered ID and active pairs |
| GET, POST | `/admin/homepage/sections/{id}/products` | List or assign manual products |
| DELETE | `/admin/homepage/sections/{id}/products/{productId}` | Remove an assignment |
| GET | `/admin/storefront/categories`, `/admin/storefront/brands` | Read visibility settings |
| PATCH | `/admin/storefront/{kind}/{id}` | Set `visible` for a category or brand |

Product requests accept an optional `placement` object. See `PlacementRequest.java` and `SectionRequest.java` for validation and field definitions.

## Database and deployment

Flyway V36 adds placement and publication fields, category and brand visibility, section and assignment tables, and a bounded-retention view-event table. Existing active products remain published, with publication dates copied from creation dates. Existing inactive products become archived. Available price history supplies the price source. Existing media and product relationships are preserved.

V36 was exercised against disposable PostgreSQL. It has not been applied to the existing application database. Before deploying, obtain approval, take and verify a fresh backup, review the target schema and Flyway history, and test the migration on a restored copy. The existing launcher deliberately disables Flyway by default and has a separate cloud approval gate. Do not bypass it. Deploy the matching backend and frontend after the approved migration. If rollback is needed, stop the new application and restore the verified backup under the existing recovery procedure. No down migration is provided.

## Verification

Run `bash scripts/test_backend_isolated.sh` and `bash scripts/test_browser_isolated.sh`. Both create disposable loopback PostgreSQL instances. Browser screenshots from the admin test are saved in `output/playwright/`. Live Supabase and R2 operations are outside these isolated tests. R2 live lifecycle tests require their separate opt-in configuration.

The isolated backend run completed with 194 tests, zero failures or errors, and three skips. The browser suite passed 16 tests across desktop and mobile, including the Shop by Brand divider check. The skipped tests include the opt-in live R2 lifecycle checks.

The existing frontend retains labelled category previews for empty catalogue pages. Homepage product sections use only the backend selection. Existing external brand links remain available where already present.
