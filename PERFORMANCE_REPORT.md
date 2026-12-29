# NOVA performance report

## Search experiment

`scripts/benchmark_catalog_search.sh` starts a disposable PostgreSQL instance and creates 100,000 synthetic rows. The query uses the same four lowercased substring predicates as the catalogue search, ordered by ID and limited to 48.

| Plan | Execution time |
|---|---:|
| Sequential scan | 92.046 ms |
| Four GIN trigram expression indexes | 3.912 ms |

The indexed synthetic table and indexes used 44 MB. This single local experiment is approximately 23.5 times faster for the chosen selective query. It is sensitive to data distribution, cache state and query length. It does not predict production latency.

The optional rollout SQL in `scripts/operations/catalog_search_trigrams.sql` creates indexes concurrently outside a transaction. Review extension privileges, storage, write overhead and existing indexes before executing it. It has not been run against a production database. Check index validity after interrupted builds.

## Local load probe

The isolated browser runner with `NOVA_E2E_LOAD=true` issued 100 read-only catalogue searches using eight workers. One run measured 0.360 seconds, 277.7 requests/second, p50 1.8 ms, p95 334.3 ms and zero errors. The backend process RSS was 411,840 KiB before and 415,520 KiB after. The process CPU readings from `ps` were 128.6% and 42.7%, which are not interval CPU measurements. PostgreSQL reported six connections after the probe, including the observer connection.

The small seeded catalogue and warm application cache dominate this result. No sustained throughput, peak CPU, memory peak, production data or concurrency capacity guarantee was established.

## Changes and remaining work

Category hierarchy traversal is cached with invalidation on category changes. Product mutations evict search suggestions and product caches. Local caches have bounded entries and TTLs. Redis has separate TTL policies and needs server-side memory and eviction configuration. Existing pagination caps page size at 48.

Next measure representative production-like data in an isolated environment, compare plans for common and short terms, inspect count-query costs, track connection pool saturation, and run longer load and failover tests. No production query was executed.
