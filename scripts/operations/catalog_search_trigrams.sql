-- Optional production rollout. Review database privileges, capacity and workload first.
-- Run via psql with autocommit, outside a transaction. Not run by the application.
-- pg_trgm may already reside in the Supabase extensions schema.
CREATE EXTENSION IF NOT EXISTS pg_trgm;
SET search_path TO public, extensions, pg_catalog;
CREATE INDEX CONCURRENTLY IF NOT EXISTS idx_products_lower_name_trgm
  ON public.products USING gin (lower(name) gin_trgm_ops);
CREATE INDEX CONCURRENTLY IF NOT EXISTS idx_products_lower_brand_trgm
  ON public.products USING gin (lower(brand) gin_trgm_ops);
CREATE INDEX CONCURRENTLY IF NOT EXISTS idx_products_lower_description_trgm
  ON public.products USING gin (lower(description) gin_trgm_ops);
CREATE INDEX CONCURRENTLY IF NOT EXISTS idx_products_lower_features_trgm
  ON public.products USING gin (lower(feature_summary) gin_trgm_ops);
ANALYZE public.products;
-- Check pg_index.indisvalid after an interrupted build. Remove invalid indexes
-- only after review and rerun the corresponding CREATE INDEX CONCURRENTLY.
