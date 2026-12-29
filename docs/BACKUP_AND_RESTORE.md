# NOVA backup and restore

## Verified backup created for this migration

Location: `/private/tmp/NOVA-cloud-migration-backup-20261205T003421+0530`

It contains a PostgreSQL custom-format dump, schema-only SQL, Flyway history, exact row counts for 36 public tables, a readable `pg_restore` table of contents, an archive of the 52 local frontend asset files, a per-file media manifest, `SHA256SUMS.txt`, and `VERIFICATION_REPORT.txt`. The database was PostgreSQL 16.16 and the highest applied Flyway version by `installed_rank` was 28. The isolated restore matched table names and exact row counts. The original database was not modified, and the isolated verification database was dropped. No cloud upload or switch occurred.

The snapshot was written outside the Git repository. `/private/tmp` is temporary system storage; copy this directory to a durable, access-controlled backup location before a machine restart or before relying on it for production rollback.

## Reusable backup

```sh
scripts/backup_local_postgres.sh
```

By default this creates a mode-700 timestamped folder under `~/Backups/nova`, outside the repository. Override the destination with `NOVA_BACKUP_ROOT`. It only accepts a PostgreSQL URL and password from the private environment; it rejects remote database hosts and `NOVA_DB_MODE=cloud`. It creates the custom dump, schema-only dump, Flyway history, table counts, and local media archive, then verifies the custom dump TOC and artifact SHA-256 checksums.

For a generated temporary database restore check:

```sh
scripts/verify_backup_restore.sh /path/to/backup --confirm-create-drop-temporary-database
```

This explicitly creates a uniquely named local verification database, restores into it without owner/ACL changes, checks all public table row counts, and drops only that generated database. It refuses cloud mode. Do not pass a production database as its target.

## Restore guidance

For a new, isolated PostgreSQL target, first inspect it and confirm it has no application tables to preserve. After explicit approval, restore the application schema without dropping existing objects:

```sh
PGSERVICEFILE=/secure/path/pg_service.conf PGPASSFILE=/secure/path/.pgpass \
  pg_restore --exit-on-error --no-owner --no-acl --schema=public \
    --dbname='service=nova-target' /path/to/nova.dump
```

Supply target credentials through a protected PostgreSQL service file, `.pgpass` with mode 0600, or a secret manager. Do not add passwords to command history. Do not use `--clean`, `--create`, `DROP`, or `TRUNCATE`. If the target `public` schema is not empty, stop and prepare a reviewed reconciliation plan rather than restoring over it.

After restore, compare `table_record_counts.csv`, Flyway checksums, sequences, constraints, indexes, role grants, and application smoke journeys before any primary database switch.
