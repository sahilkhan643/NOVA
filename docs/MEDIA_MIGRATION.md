# NOVA image storage migration

## Result

Cloudflare R2 is the configured primary image store (`NOVA_IMAGE_STORAGE=r2`). The backend reads R2 credentials only from private runtime environment variables; the Angular bundle contains the public base URL and public object keys only. Cloudinary code, objects, and local source files remain intact for recovery. No cleanup has been performed.

## Completed migration

- Audited 186 local image assets in `frontend/src/assets`: 28,344,815 source bytes and 186 distinct SHA-256 contents. Lossless optimization reduced the uploaded asset payload to 20,511,919 bytes.
- Uploaded all 186 assets to the `nova-assets` public bucket with deterministic category folders and unique content-addressed product image keys. Each object was checked for size, SHA-256 metadata, and public HTTPS retrieval. The generated `frontend/r2-asset-map.json` maps existing local references to R2 keys.
- Updated 58 Supabase `products` rows in one transaction. Each row now has its R2 HTTPS URL and matching R2 object key. Post-update read-only verification found 58 R2 URLs, 58 unique keys, zero local paths, zero Cloudinary product URLs, and zero missing R2 objects. Existing product IDs and relationships were unchanged.
- The R2 bucket currently contains 187 objects totaling 20,833,050 bytes: 186 migrated assets plus one pre-existing object. This is 9,642,843,366 bytes below NOVA's 9 GB application upload cap. Cloudflare account billing/plan usage is not inferred from the application cap.
- A real test upload was retrieved through the public development URL in a browser and deleted afterward. The earlier 403 came from the migration check using Python's default user agent; a browser-like user agent returned HTTP 200. The migration utility now uses that user agent when checking public URLs.
- Post-cutover browser checks: storefront had 25 R2 image references, 13 loaded in the viewport check, 12 still deferred/lazy, and zero broken images. Beauty loaded all 28 images from R2 with zero broken images; All Beauty Brands loaded all 56 logos from R2 with zero broken images. The Toys category page resolved its sample product image to the migrated R2 object, and the direct public R2 image opened in the browser at 1983×793. Lazy-loaded images were forced into view before the final Beauty and brand checks.
- Angular production build passed after injecting the public R2 base URL. A scan of the generated frontend bundles found no R2 access key, R2 secret, Supabase password, or Cloudinary API secret.

## Backups and rollback

- Preflight local media backup: `NOVA-Backups/R2-media-preflight-20261207T190429+0530/`. It contains the full image archive, source manifest, and `SHA256SUMS`; checksums match. The directory is mode `0700`; files are mode `0600`.
- Applied Supabase URL/key snapshot and rollback map: `NOVA-Backups/R2-db-images-20261207T191448329245+0530/`. Checksums match; directory is mode `0700` and files are mode `0600`.
- Dry-run snapshot: `NOVA-Backups/R2-db-images-20261207T191411855354+0530/`. Checksums match; directory is mode `0700` and files are mode `0600`.
- Earlier protected backup remains at `NOVA-Backups/R2-media-20261206T051244+0530/`; its three checksums and 160/160 asset contents were verified before the new preflight backup.
- To restore product references, run `python3 scripts/update_r2_product_image_refs.py --rollback <rollback-csv>`. Review the CSV and confirm the target database before running. Do not remove local images, Cloudinary objects, or R2 objects as part of rollback.
- For a full application rollback, restore the product-reference CSV first, switch `NOVA_IMAGE_STORAGE` back to `cloudinary` and restart Spring Boot, then build the frontend without the R2 public base URL/asset map so local paths are used again. Leave migrated R2 objects in place until a separate cleanup approval; this avoids deleting objects still referenced by an older bundle or browser cache.

## Re-run and recovery commands

The local asset migration is resumable and idempotent. Dry-run is the default and writes a protected manifest under `NOVA-Backups/`:

```sh
python3 scripts/r2_media_migration.py
python3 scripts/r2_media_migration.py --check
python3 scripts/r2_media_migration.py --test-upload
NOVA_APPROVED_R2_BULK_UPLOAD=true python3 scripts/r2_media_migration.py --upload
python3 scripts/update_r2_product_image_refs.py
NOVA_APPROVED_R2_DB_IMAGE_UPDATE=true python3 scripts/update_r2_product_image_refs.py --apply
```

The upload script preserves filenames where practical, deduplicates identical content, does not overwrite unrelated objects, validates formats and size, and verifies each public URL. It reads secrets from `.env` or the process environment and never prints secret values. Re-running skips already verified objects. The database updater writes a rollback CSV and checksum file before applying updates; the update is transactional and refuses to proceed if any current local product path is unmapped.

## Existing integrations and limits

- Spring Boot has R2-backed product image upload, replacement, moderation, visibility, and hidden-image deletion endpoints under `/api/v1/admin/products/{productId}/image`. Managed banners, brand/category/review media use `/api/v1/admin/media`; private documents fail closed without a separate private bucket. R2 usage is exposed to the admin dashboard at `/api/v1/admin/media/storage-usage`.
- Product upload requires image provenance, alt text, and rights confirmation. Replacing an R2 object schedules orphan cleanup after the database transaction commits; deletion requires the product image to be hidden first. The controller is ADMIN-protected. On 2026-12-08, authenticated admin E2E tests used two uniquely named, ₹1 isolated fixtures: upload, same-content deduplication across products, approval/rejection, visibility, replacement, and hide-before-delete passed. The shared first object remained publicly readable after deleting one product's reference. Both test objects returned Cloudflare 404 after the final references were removed.
- The Cloudinary API listed 60 unlinked objects totaling 52,356,388 bytes, primarily under sample-named folders. Supabase products and `media_assets` contained no references to them. They were not copied because ownership, purpose, and rehosting rights could not be established. Cloudinary originals remain untouched.
- 19 Swiss Beauty product image references use a third-party CDN. They remain unchanged because rehosting authorization was not established. Other external image URLs are passed through by the frontend resolver rather than copied.
- Local assets and the Cloudinary adapter remain available in code as recovery material. The active `.env` selects R2. A separate private R2 bucket is still required before private-document storage can be enabled.

## Remaining verification

- Browser verification of the customer storefront, Beauty landing, and full All Beauty Brands directory previously passed with zero broken R2 images. On 2026-12-08, lazy category and product sections across the storefront were scrolled into view and their R2 images rendered. A full purchase workflow was not exercised.
- Spring Boot is running with the R2 provider and Supabase configuration. `mvn test` passed: 11 tests run, 9 passed, 2 explicitly skipped by isolated-database/Upstash gates, and 0 failures. `R2ProductImageStorageTest` now covers invalid image signatures and the 5 MiB upload limit. Angular production build passed and emitted `frontend/dist`.
- Browser health checks returned `UP` for Spring Boot (`/api/v1/health`) and FastAPI advisor (`/api/v1/health`, deterministic provider); Angular storefront and admin pages rendered on port 4201.
- Authenticated admin lifecycle tests were run against the live Supabase catalogue using isolated fixtures, then the two fixture products and their two dependent price-history rows were removed in a guarded transaction. A post-cleanup admin reload showed 58 products; the SQL audit found no cart, order, review, wishlist, alert, budget, or other customer references. Both temporary R2 test object URLs returned 404 after cleanup.
- Third-party Swiss Beauty CDN images and unlinked Cloudinary sample objects remain outside the migration until their rights and ownership are confirmed.
- Do not delete original local files or Cloudinary content until the admin workflow and all remaining product/category pages have been reviewed and separate cleanup approval is recorded.

## Remaining-task verification — 2026-12-08

### Current completion gate

The core R2 image migration and authenticated image lifecycle are **complete**. On 2026-12-08, the authenticated administrator workflow passed upload, same-content deduplication, approval/rejection, visibility, replacement, hide-before-delete, shared-object retention, and final deletion. An unauthenticated `GET /api/v1/admin/products` returned HTTP 401. Invalid-signature and over-5-MiB rejection are covered by backend storage tests; a separate browser-file-chooser negative multipart test remains optional follow-up verification.

The previous migration remains intact: 186 local assets uploaded, 58 Supabase product references updated, and the migration was not rerun. A namespace-aware, authenticated read-only R2 listing after fixture cleanup found 187 objects totaling 20,833,050 bytes, with zero E2E test keys. Product URL/key verification remains 58 URLs, 58 unique keys, and zero missing objects. The current development public base URL is an `r2.dev` hostname. Production custom-domain and cache setup remain pending; R2 confirms that its development URL is not intended for production caching/WAF, while custom domains provide cache support ([public buckets](https://developers.cloudflare.com/r2/buckets/public-buckets/), [R2 cache](https://developers.cloudflare.com/cache/interaction-cloudflare-products/r2/)).

### Code review and safety fix

- Product image upload, moderation (`APPROVED`/`REJECTED`), visibility (`ACTIVE`/`HIDDEN`), and hide-before-delete routes are restricted to `ADMIN` by Spring Security. Upload validation checks image magic bytes (JPEG/PNG/WebP), a configurable 5 MiB default limit, non-empty alt text, provenance, rights attestation, and a server-side R2 configuration. R2 failures return a generic server error without logging credentials.
- Product keys are content-addressed in the `nova/products/` namespace. Replacing a product image waits until the DB transaction commits and checks for other product references before deleting the previous object. Hiding is required before deletion; the object is deleted only after the product row is cleared and no product row refers to the key.
- The review found a separate rollback hazard in public `media_assets`: a failed DB transaction could unconditionally delete a content-addressed R2 key that the upload had reused. `MediaAssetService.cleanupOnRollback` now retains the ambiguous object for review rather than risk deleting shared media. This can leave an orphan after rollback, which is safer and can be identified by a later inventory reconciliation.
- The product image and media-asset object namespaces are separate (`nova/products/` versus `nova/categories/`, `nova/brands/`, banners, and reviews), so equal image bytes in different asset types do not share an object key.

### Current build and test results

- Angular production build passed with the configured public R2 base URL. The build rewrote 186 mapped local asset references. Bundle inspection found 49 literal R2 URL occurrences and no R2 secret, Cloudinary secret, database password, or Supabase service secret. The only remaining local-path strings are two dynamic templates for brand logos and Beauty reference images; the runtime resolver maps those paths through the verified R2 asset map. On 2026-12-08, lazy storefront category and product sections were scrolled into view and rendered without visible broken images; earlier Beauty and All Beauty Brands checks loaded 28 and 56 R2 images respectively with zero broken images.
- Backend `mvn test` passed on the installed Java 21 runtime with the already resolved Mockito core loaded as a startup Java agent. Result: 11 tests run, 9 passed, 2 integration tests skipped by their explicit `NOVA_ISOLATED_TEST_DATABASE` and `NOVA_UPSTASH_TEST_ENABLED` gates, 0 failures. This included R2 invalid-signature, 5 MiB limit, private-bucket fail-closed, and ambiguous rollback-retention checks. The backend test run compiled the application and tests.
- `mvn package -DskipTests` also passed and produced `backend/target/nova-api-0.1.0-SNAPSHOT.jar`. The first attempt could not update Maven's `.lastUpdated` cache file outside the writable workspace; rerunning with approved workspace access completed successfully. No Maven dependency or project configuration was changed to work around it.
- The public R2 bucket stores uploads with `Cache-Control: public, max-age=3600, immutable`. Because object paths include a content hash, immutable caching is appropriate; on a production custom domain, consider a longer cache lifetime (for example one year), then purge only after any content-addressing/versioning policy changes. R2 CORS should allow only the deployed storefront origins and required read methods if browser `fetch`/canvas reads are used; include `Origin` during verification and purge cached objects after CORS policy changes ([CORS](https://developers.cloudflare.com/r2/buckets/cors/)).

### Image inventory review

- The source tree has 186 image assets represented in `frontend/r2-asset-map.json`, matching the 186 successfully uploaded assets. The filesystem also contains two `.DS_Store` metadata files; they are not media and are not in the R2 map.
- A literal-name scan reports many files without their basename appearing in application source because brand/category filenames and contact-sheet crops are built dynamically. These are not safe-to-delete candidates. All 186 mapped originals remain in place; no local asset was deleted.
- The 19 Swiss Beauty images in `frontend/src/app/swiss-beauty-collection.ts` continue to use the Swiss Beauty CDN. They were not downloaded or rehosted; usage rights still need confirmation.
- The prior read-only Cloudinary inventory found 60 objects (52,356,388 bytes) and no references from Supabase `products` or `media_assets`. The objects remain untouched. See [CLOUDINARY_CLEANUP_REPORT.md](CLOUDINARY_CLEANUP_REPORT.md). Cloudinary API access was unavailable during this continuation, so a fresh object-ID inventory is still needed before a deletion review.

### Production domain and private storage

- The current configured public hostname is Cloudflare's managed `r2.dev` development hostname. It is suitable for the verified development setup, but Cloudflare says `r2.dev` does not provide custom-domain cache/WAF capabilities. Production readiness requires selecting a domain controlled by NOVA, attaching a custom domain to `nova-assets`, validating its TLS and public image paths, setting the frontend public base URL to that hostname, then running browser smoke tests before release. No domain was invented or changed here.
- Private document methods already fail closed when `R2_PRIVATE_BUCKET` is blank and generate an owner-scoped, short-lived signed `GET` URL using the S3 API endpoint. The user document controller derives the owner from the authenticated JWT. A production private-storage rollout should create a separate non-public bucket, use a least-privilege server-only token, enable server-side encryption and lifecycle/retention policy, test owner authorization and 403 behavior, then verify signed downloads and expiry. Keep private URLs out of logs and public catalogue responses. Cloudflare presigned URLs are bearer tokens and work with the S3 API domain, not custom domains; keep them short-lived ([presigned URLs](https://developers.cloudflare.com/r2/api/s3/presigned-urls/)).

### Still pending

1. Add an isolated HTTP/browser negative multipart test for invalid signatures and over-5-MiB uploads. Backend rejection is covered by unit tests; the browser file-chooser path was not exercised.
2. Optionally refresh a machine-readable full-page image inventory for lazy storefront images, Beauty, and All Beauty Brands after the latest production build. Browser checks found no visible broken images; Beauty and brand pages previously reported 28/56 loaded with zero broken.
3. Refresh the Cloudinary object-level cleanup candidate report when Cloudinary API access is available. No Cloudinary deletion is authorized. R2 has been re-enumerated after fixture cleanup: 187 objects / 20,833,050 bytes, zero E2E keys.
4. Choose and configure a production custom domain and confirm CORS/cache behavior there. Keep the development URL until production verification passes.
5. Configure and test the separate private bucket before enabling private-document uploads.

### Rollback and preservation

No original local image, Cloudinary object, live product, or backup was deleted. The two explicitly isolated E2E test products (IDs 59 and 60), their two product-price-history rows, and their two unique R2 objects were cleaned up after a complete reference audit; the two public keys now return 404 and the catalogue returned to 58 products. For the migration itself, use the pre-existing rollback CSV instructions above; leave migrated R2 objects in place until a separate cleanup approval. The rollback-safety fix intentionally prefers an unlinked object over deleting an object whose ownership is uncertain.
