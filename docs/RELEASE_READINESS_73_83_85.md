# Release readiness: gateway, capacity, React cutover and database

**Status: IN PROGRESS — this document does not authorize a production cutover.**

This record separates code/CI evidence from work that requires an isolated staging environment, hosting decisions, database rehearsal or browser-level verification. All development changes target `develop`; `master` and production remain untouched until an explicit release decision.

## Database migration — Flyway to Liquibase

PR #137 replaced Flyway with Liquibase on `develop`. This merge is code delivery, not proof that a live database has been safely cut over.

### Code/CI gate

- [x] Liquibase is the only active Spring Boot migration runner.
- [x] Existing PostgreSQL migration SQL is retained in ordered Liquibase changesets.
- [x] Existing Flyway-managed databases are guarded: successful Flyway V7 history is required.
- [x] Existing Flyway databases are baselined without replaying the old migration SQL.
- [x] `flyway_schema_history` is retained as an audit record.
- [x] Hibernate remains configured with `ddl-auto: validate`.
- [x] PostgreSQL Testcontainers migration tests and Docker image build pass in PR #137 CI.

### External staging gate — still required

- [ ] Identify the actual schema/migration state of each target database without changing it.
- [ ] Take a fresh backup and prove that it can be restored to an isolated database.
- [ ] Rehearse Liquibase startup against a production-like copy of a database at successful Flyway V7.
- [ ] Verify Liquibase `DATABASECHANGELOG` entries and confirm no legacy migration SQL was replayed.
- [ ] Verify application startup, Hibernate validation and critical HR read/write workflows against the rehearsed database.
- [ ] Exercise failure recovery on a disposable copy; document operator actions and stop conditions.
- [ ] Schedule production cutover only after review of the rehearsal evidence, backup/restore result and rollback plan.

Do not point CI or local tests at production. Do not delete `flyway_schema_history`, `DATABASECHANGELOG` or `DATABASECHANGELOGLOCK` as a troubleshooting shortcut. A schema below Flyway V7 must not be guessed into a baseline; halt and reconcile it separately.

## Issue #85 — single public API entry point

The existing `gateway/` module is the selected gateway. Do not create or deploy a second gateway, and do not point the React frontend at an unverified gateway URL.

### Code/CI gate

- [x] Standalone reactive gateway module and Docker image.
- [x] Explicit routes for EMS API areas, including employee self-service.
- [x] Shared JWT validation and defense-in-depth role checks.
- [x] Redis-backed rate limiting, bounded metrics, health probes and resilience controls.
- [x] Gateway automated tests and Docker image build in CI.

### External staging gate — still required

- [ ] Choose a hosting topology that supports the required private gateway-to-backend network path.
- [ ] Provision a separately scalable gateway and persistent/managed Redis on that network.
- [ ] Configure the same JWT signing secret in gateway and backend, plus a distinct management key, through the hosting secret manager.
- [ ] Configure exact React production CORS origin and trusted proxy CIDRs.
- [ ] Exercise all React API workflows through the deployed gateway, including multipart photo uploads and binary payslip downloads.
- [ ] Verify 401/403, 413, 429, Redis outage, backend outage, timeouts, circuit breakers, CORS and correlation IDs.
- [ ] Only after all checks pass, update the frontend API origin and verify browser traffic no longer calls the backend origin directly.

**Hosting constraint:** the backend has previously been documented as a Render Free web service. Render Free web services cannot receive private-network traffic, so the strict private-upstream requirement cannot be met by simply adding a gateway while retaining that backend plan. Confirm current hosting and choose a compatible topology; do not silently downgrade the requirement to a publicly reachable backend.

## Issue #83 — measurable capacity

One million registered users is a scale objective; one million simultaneous active users is an unverified stretch target. Neither is a capacity claim.

### Code/CI gate

- [x] Gateway resilience, rate limiting, health and bounded request metrics.
- [x] Guarded read-only k6 capacity harness with production-host blocking and a single-generator VU cap.
- [x] Environment-backed Hikari pool sizing and lifecycle settings. Defaults remain conservative; do not raise them without a database connection budget.

### Staging measurement gate — still required

- [ ] Define the real workload mix, active-session assumptions, request rate and SLOs.
- [ ] Provision isolated staging with representative gateway/backend replicas, Redis, PostgreSQL capacity and synthetic data.
- [ ] Run progressive distributed k6 stages only after each prior stage is stable.
- [ ] Record run IDs, environment, VUs, achieved RPS, p50/p95/p99, errors, CPU, memory, JVM GC, Hikari active/pending connections, slow queries/locks and Redis latency.
- [ ] Run soak, spike, dependency-failure and recovery tests.
- [ ] Publish the highest measured capacity and limitations. Never extrapolate a million-user result from a small smoke test.

Do not run stress tests against production or public Render services. Do not disable authorization or rate limits to improve benchmark numbers.

## Issue #73 — React-only UI and Thymeleaf retirement

The backend React-only cutover was merged in PR #131. This establishes the API-only backend direction; it does not prove complete browser workflow parity in a live environment.

### Remaining parity and release gate

- [ ] Run browser-driven React-to-backend E2E tests against an isolated non-production deployment for every staff and employee workflow.
- [ ] Verify validation/error behavior, employee photo upload/display, profile updates, payroll CRUD, PDF downloads, user lifecycle, notifications and role-specific screens.
- [ ] Verify production deployment and rollback plans without changing the live `master` branch as part of this development work.

Do not claim live workflow parity based only on unit or MockMvc tests. Record test evidence, environment and known limitations.

## Production configuration and operations

Before production release, verify the effective environment configuration and hosting secret settings:

- [ ] `DB_URL`, `DB_USERNAME` and `DB_PASSWORD` point only to the intended managed PostgreSQL instance.
- [ ] `JWT_SECRET` is a strong Base64 HMAC key and is configured consistently for backend and gateway; it is not present in frontend build variables.
- [ ] `CORS_ALLOWED_ORIGIN` and `EMS_CORS_ALLOWED_ORIGINS` contain only the intended HTTPS frontend origin(s).
- [ ] `EMS_MANAGEMENT_API_KEY` is a separate secret and is not exposed to browsers.
- [ ] Mail and Sentry credentials are optional and supplied only when those integrations are enabled.
- [ ] Database pool maximums are budgeted across the maximum number of backend replicas.
- [ ] HTTPS, trusted proxy settings, upload persistence, health probes and log redaction are verified.
- [ ] Backups, restore procedure, migration failure handling and rollback owner are documented and tested.
- [ ] Automated production-profile configuration validation is added and passes before release.

Do not use development profile defaults in a shared or production environment. Do not expose Actuator, Swagger or management endpoints without an explicit access policy.

## Merge and closure policy

- All code changes target `develop`; `master` and production remain untouched until explicitly authorized.
- CI, integration tests and Docker builds must pass before merge.
- A passing CI run is not a substitute for staging, browser workflow, database migration, backup/restore or capacity evidence.
- Keep the project marked IN PROGRESS until required release gates have been completed and reviewed.
