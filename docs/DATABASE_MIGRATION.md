# NOVA PostgreSQL migration

## Historical migration record (5 December 2026)

The earlier report recorded an approved restore and cutover. The current 16 December audit found the local database active and the configured Supabase pooler unreachable. The historical cloud results below have not been reconfirmed. See [the current audit](../NOVA_CURRENT_AUDIT.md). The local PostgreSQL database remains intact.

- Final protected backup: `/Users/shahilkhan/NOVA-Backups/20261205T045645+0530` (39 tables, 147 rows, Flyway V1–V30). All SHA-256 entries pass.
- The approved restore was run against an empty Supabase `public` schema in one transaction, without dropping objects. The restore used the custom dump from the pre-stop snapshot; the final snapshot’s latest refresh-token row was then synchronized without deleting target data.
- Current Supabase: 39 public tables and 148 rows. Compared with the final backup, the only count difference is `refresh_tokens` (38 source, 39 target); one session-refresh record was created by the running application. Other table counts match.
- The 30 Flyway versions/checksums match. Schema inventory: 304 columns, 163 constraints, 109 valid indexes, 35 sequences, zero views. Constraints are equivalent between PostgreSQL 16 and 17; deparser formatting differs. No invalid indexes or unvalidated constraints were found.
- At the time, Spring Boot ran with profile `cloud`, Supabase Session Pooler, TLS, and `ddl-auto: validate`. Flyway validated V1–V30 and found the schema current.
- The code has a CORS fix for the `Idempotency-Key` order header. The live preflight and the isolated order/inventory integration test pass. A live authenticated order was not retried after the browser session expired during a rollback cycle; the live no-payment order/cancel smoke check remains pending.

The complete verification record is in [`TESTING_REPORT.md`](TESTING_REPORT.md). The Supabase dashboard Table Editor redirected to sign-in; row counts and the new session row were verified through read-only PostgreSQL queries.

## Private configuration

Keep connection credentials in the ignored root `.env` or a secret manager. The private `.env` should stay mode `0600`. Never place credentials in frontend variables, reports, shell history, or Git.

Cloud mode uses the Session Pooler JDBC URL and these aliases:

```text
NOVA_DB_MODE=cloud
SPRING_PROFILES_ACTIVE=cloud
NOVA_CLOUD_SWITCH_APPROVED=false
NOVA_CLOUD_FLYWAY_APPROVED=false
DB_URL=${SUPABASE_DB_URL}
DB_USERNAME=${SUPABASE_DB_USERNAME}
DB_PASSWORD=${SUPABASE_DB_PASSWORD}
```

`DB_URL` must require TLS, such as `sslmode=require`. `run-local.sh` resolves and exports the database aliases before starting Spring Boot. The local profile remains available using `NOVA_DB_MODE=local`, `SPRING_PROFILES_ACTIVE=local`, and local-only PostgreSQL credentials. Do not reuse Supabase credentials for the local profile.

## Read-only comparison and restore safeguards

`scripts/dry_run_database_migration.py --inspect` opens read-only sessions and compares table counts, columns, constraints, indexes, sequences, views, and Flyway history. Its session sets PostgreSQL `default_transaction_read_only=on`. It does not run DDL, DML, `pg_restore`, or Flyway.

The historical restore followed these safeguards:

1. Verify the local backup and SHA-256 manifest; preserve the original database and backups.
2. Confirm the target `public` schema is empty before restore.
3. Restore the `public` custom dump with `--exit-on-error --single-transaction --no-owner --no-acl --schema=public`; do not use `--clean`, `DROP SCHEMA`, `TRUNCATE`, `Flyway clean`, or Hibernate schema creation.
4. Compare table and row counts, Flyway checksums, constraints, indexes, and sequence values. Preserve PostgreSQL-managed Supabase schemas outside the application migration.
5. Keep the local database and permanent backup until the cloud period has been accepted.

The earlier restore was authorized by the user. The current private configuration selects local PostgreSQL with both cloud approval gates closed. Any future restore or migration requires a fresh review and approval.

## Safe application rollback

If a critical live verification fails:

1. Stop the NOVA launcher cleanly with Ctrl+C.
2. Set `NOVA_DB_MODE=local` and `SPRING_PROFILES_ACTIVE=local` in the private `.env`.
3. Set `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD` to the verified local PostgreSQL connection, or remove the cloud aliases so the local profile defaults apply.
4. Set both cloud approval flags to `false`, then start `bash run-local.sh` and confirm the active profile and database in startup logs.
5. Leave Supabase data and all backups untouched. Do not restore over the local source.

After the connection and schema checks pass, request approval before switching the primary database or enabling cloud migrations. PostgreSQL remains the source of truth. Redis is only a cache and rate-limit service.
