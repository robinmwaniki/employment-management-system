# Database migration and Flyway cutover

Liquibase is the only active schema migration engine on the `develop` branch. The
master changelog is `src/main/resources/db/changelog/db.changelog-master.xml`;
changeset author is `robin`. PostgreSQL-specific migration SQL is retained under
`src/main/resources/db/changelog/sql/` and is executed by ordered XML changesets.
Do not add a second migration engine or edit an applied changeset.

## Supported database and application configuration

- PostgreSQL 18 is the version exercised by the backend Testcontainers migration
  and integration tests. Other PostgreSQL major versions are not declared verified
  by this suite.
- The application uses the standard PostgreSQL JDBC URL supplied through
  `DB_URL`, with `DB_USERNAME` and `DB_PASSWORD`. Migration code does not rely
  on a Render-specific hostname, pooler, or filesystem.
- Hibernate uses `ddl-auto: validate`; Liquibase owns schema changes and Hibernate
  must not create or update database objects.
- HikariCP settings can be tuned with `DB_POOL_SIZE`, `DB_MIN_IDLE`,
  `DB_CONNECTION_TIMEOUT_MS`, `DB_VALIDATION_TIMEOUT_MS`,
  `DB_IDLE_TIMEOUT_MS`, `DB_MAX_LIFETIME_MS`, `DB_KEEPALIVE_TIME_MS`, and
  `DB_LEAK_DETECTION_THRESHOLD_MS`. Set pool size against the database connection
  budget and the total number of application replicas.

## Fresh databases

Liquibase creates the schema from the ordered changesets. The fresh-database
PostgreSQL Testcontainers test verifies expected tables, permission catalogue,
constraints and indexes, and confirms that a second update is a no-op.

## Existing Hibernate-created databases

The legacy-schema Testcontainers test creates a representative pre-migration
schema with synthetic data and verifies payroll-month conversion, employee data,
attendance constraints, optimistic-lock columns, statutory payroll fields,
company profile preservation, and access-role backfill.

## Existing Flyway-managed databases

The production branch currently uses Flyway V1–V7. The Liquibase cutover is
intended only for a database whose latest successful Flyway version is exactly
V7 and whose history contains no failed migration entries.

The first Liquibase guard halts startup if the successful version is not V7 or if
any failed Flyway history row exists. The seven equivalent Liquibase changesets
for V1–V7 use `MARK_RAN` when `flyway_schema_history` exists, so their SQL is not
replayed and existing rows are not rewritten by those changesets. Newer Liquibase
changesets execute normally after the baseline. The Flyway history table is
deliberately retained as an audit record; do not drop it.

A database below V7, with a failed Flyway entry, or with unexpected history must
first be reconciled using the existing Flyway process and reviewed against a
verified backup. Do not repair, delete, or edit migration history by guesswork.
The Liquibase guard and its Testcontainers tests run only against disposable
databases; they do not connect to production.

## Safe deployment sequence

1. Confirm the exact database endpoint and PostgreSQL major version from the
   deployment environment without printing credentials into logs or tickets.
2. Schedule a maintenance window and pause application writes before the schema
   migration. Ensure only one application instance can run migrations.
3. Take a database backup using the provider's supported PostgreSQL backup
   facility or `pg_dump`. Store it outside the application container and restrict
   access because it contains employee and payroll data.
4. Verify the backup archive can be listed with `pg_restore --list`. Restore it
   into a separate, isolated PostgreSQL database and run migration/integration
   checks against that restored copy. Never use the live client database as a
   migration-test target.
5. Verify Flyway history is complete through V7 and contains no failed rows. If
   it is not, stop; do not run the Liquibase cutover.
6. Deploy the candidate with the production profile and monitor migration logs.
   Confirm the expected Liquibase changesets and schema state before allowing
   normal traffic.
7. Run production-safe smoke tests, then resume writes and monitor application
   errors, database connections, and query latency.

Example backup and isolated restore using PostgreSQL client tools:

```bash
pg_dump --format=custom --no-owner --no-acl \
  --file=ems-pre-migration.dump "$DB_URL"

pg_restore --list ems-pre-migration.dump

# RESTORE_DB_URL must point to a newly created, isolated, empty database.
pg_restore --no-owner --no-acl \
  --dbname="$RESTORE_DB_URL" ems-pre-migration.dump
```

Do not put database URLs or passwords in shell history, CI output, or shared
documentation. Prefer the hosting provider's secret manager and a secure
interactive or ephemeral credential mechanism.

## Failure, rollback, and recovery

- If the precondition guard halts, keep the application on the previous
  known-good release and investigate migration history on a restored copy.
- Do not manually delete `DATABASECHANGELOG`, `DATABASECHANGELOGLOCK`, or
  `flyway_schema_history`; do not edit applied changesets or mark migrations
  complete manually.
- Do not assume every DDL/data migration has a safe automatic rollback. For a
  failed or partially applied release, stop writes, preserve logs and the backup,
  diagnose on an isolated restore, and prepare a reviewed forward-fix migration.
- If recovery requires restoring data, restore to a separate database first,
  validate application invariants, and only then plan a controlled endpoint
  switch. Never run `pg_restore --clean` against the live client database.
- Keep the pre-migration backup until the release has passed its agreed
  observation period and the restore has been verified.

## Test coverage and safety boundary

- `LiquibaseFreshDatabaseIntegrationTests` covers empty PostgreSQL bootstrap and
  idempotent repeat execution.
- `LegacySchemaMigrationTests` covers an existing Hibernate-created schema with
  representative employee, payroll, and HR data.
- `LiquibaseFlywayCutoverTests` covers Flyway V7 baselining without SQL replay
  and rejects a history containing a failed later migration.
- The CI workflow explicitly verifies Docker availability, runs Maven
  `verify`, and fails if any required PostgreSQL integration suite is missing,
  skipped, or reports failures.
- These tests use disposable PostgreSQL 18 Testcontainers instances. They do not
  prove that a provider's backup service, networking, TLS, restore permissions,
  or production database state is correct. Those remain staging and release gates.
