# Cloudinary object cleanup review

**Reviewed:** 2026-12-07  
**Decision:** no objects deleted; no deletion is authorized.

## Inventory summary

| Check | Result |
| --- | ---: |
| Cloudinary image objects in the prior read-only account audit | 60 |
| Total reported object bytes | 52,356,388 (about 49.9 MiB) |
| Supabase `products` references in that audit | 0 |
| Supabase `media_assets` references in that audit | 0 |
| Objects deleted or modified | 0 |

The prior inventory described most objects as belonging to sample-named folders, with no product or managed-media rows pointing to them. That makes them **unlinked candidates for human review**, not confirmed safe-to-delete objects: other apps, external links, retained backups, or manual workflows may still use them.

## Current verification limit

The Cloudinary Admin API refresh was attempted using credentials read from the private runtime `.env`; the HTTPS request was blocked by the current execution environment (`URLError`). Credentials were not printed. The prior audit's object count and cross-reference result remain the only available verified inventory summary, and object IDs/names were not retained in this workspace. A fresh authenticated inventory export is required before considering deletion.

## Required review before cleanup

1. Run a read-only Cloudinary Admin API inventory and retain each `public_id`, resource type, folder, format, byte size, version, and `created_at` in a private report.
2. Recheck all application tables, source configuration, active builds, external references, and backups against the `public_id` and secure URL for each object.
3. Have the account owner review the exact object-level candidate list and approve any deletion separately.
4. If approved later, delete only confirmed unused object IDs, verify the response per object, and retain the inventory export and deletion results for rollback/recovery review.

Do not infer that an object is disposable from its folder name or lack of a current NOVA database reference. Keep the Cloudinary fallback and all source objects until the separate approval is recorded.
