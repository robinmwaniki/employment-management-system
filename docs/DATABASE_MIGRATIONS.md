# Database migration and Flyway cutover

Liquibase is the only active schema migration engine. The master changelog is
`src/main/resources/db/changelog/db.changelog-master.xml`; changeset author is
`robin`. PostgreSQL-specific migration SQL is retained under
`src/main/resources/db/changelog/sql/` and is executed by ordered XML changesets.

## Fresh databases

Liquibase creates the schema from the ordered changesets. Hibernate is configured
with `ddl-auto: validate` and must not create or update database objects.

## Existing Hibernate-created databases

The original V1 reconciliation migration and V2–V7 changes are applied in order.
The legacy-schema Testcontainers test verifies that payroll month conversion,
employee data, attendance constraints, optimistic-lock columns, statutory payroll
fields and company profile are preserved or created as expected.

## Existing Flyway-managed databases

Before deploying the Liquibase cutover, confirm that the database has successfully
applied Flyway V7. The first Liquibase guard requires the latest successful Flyway
version to be exactly 7. Each of the seven equivalent Liquibase changesets then
uses `MARK_RAN` when `flyway_schema_history` exists, so SQL is not replayed and
existing rows are not rewritten by the old migrations.

The Flyway history table is deliberately retained as an audit record. Do not drop
it during deployment. A database below V7 must first be brought to V7 through the
existing migration process; this Liquibase cutover intentionally halts rather
than guessing at an incomplete schema.

## Operational safeguards

- Take and verify a database backup before deploying migration-engine changes.
- Test the cutover against a production-like database copy before production.
- Do not point migration tests or demo environments at production resources.
- Do not manually delete `DATABASECHANGELOG`, `DATABASECHANGELOGLOCK`, or
  `flyway_schema_history` to recover from a failed migration.
- Review Liquibase startup logs and the changelog tables after deployment.
- Keep PostgreSQL Testcontainers integration tests enabled in CI; the tests use
  disposable PostgreSQL 18 containers and never connect to a shared database.
