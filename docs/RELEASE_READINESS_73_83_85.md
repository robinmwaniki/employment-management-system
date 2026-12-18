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
- [x] Automated production-profile configuration validation is implemented with unit coverage for required secrets, database host/TLS settings, CORS, Swagger and storage-provider configuration. Re-run the full CI suite and verify effective hosting values in isolated staging before release.

Do not use development profile defaults in a shared or production environment. Do not expose Actuator, Swagger or management endpoints without an explicit access policy.


### Application smoke-test plan — staging only

These are the minimum functional checks to execute against an isolated staging deployment before release. Record the build, environment, test account role, result and evidence for each check. Do not use production employee data.

| Area | Smoke test | Expected result |
| --- | --- | --- |
| Login | Sign in with a valid account and attempt an invalid password | Valid credentials return an authenticated session/token; invalid credentials are rejected without disclosing account existence |
| Role authorization | Call admin, HR-manager and employee endpoints with each role | Each role can access only its permitted routes; forbidden requests return 403 and unauthenticated requests return 401 |
| Employee CRUD | Create, read, update and deactivate a synthetic employee using an authorized HR/admin account | Valid changes persist; invalid input is rejected; unauthorized role cannot mutate employee records |
| Leave workflow | Submit a synthetic employee leave request, then approve/reject it as an authorized manager | State transitions and balances follow business rules; employee cannot approve their own request |
| Payroll permissions | Read payroll/payslip as an authorized role and attempt write operations as an employee | Authorized payroll reads work; employee access is restricted to own records; payroll writes require the correct staff role |
| Health | Check backend and gateway liveness/readiness endpoints | Health probes return healthy only when their required components are available; no sensitive details are exposed |
| Gateway routing | Exercise representative auth, employee, leave, payroll, upload and PDF routes through the gateway | Requests reach the intended backend route; headers, binary responses and error status codes are preserved |

These checks are planned, not yet executed. CI tests and MockMvc coverage do not count as staging smoke-test evidence.

### Rollback and recovery expectations

- Before any staging or production migration rehearsal, take a database backup and prove restoration into a separate isolated database.
- Keep the previous application and gateway image references and deployment configuration available for redeployment.
- If startup validation, Liquibase migration, health checks or smoke tests fail, stop the rollout; do not continue traffic cutover.
- Application rollback is permitted only when the previous application version is compatible with the current schema. Use expand/contract migrations for changes that cross application versions.
- Do not attempt an improvised reverse SQL migration or delete Liquibase/Flyway history. For an incompatible or failed database migration, restore the verified backup into an isolated recovery database, validate it, and obtain an explicit recovery decision before redirecting any environment.
- Record the incident, migration ID, backup/restore evidence, deployed image references, operator and recovery decision. Production restoration or traffic changes require an explicit release decision.

## Merge and closure policy

- All code changes target `develop`; `master` and production remain untouched until explicitly authorized.
- CI, integration tests and Docker builds must pass before merge.
- A passing CI run is not a substitute for staging, browser workflow, database migration, backup/restore or capacity evidence.
- Keep the project marked IN PROGRESS until required release gates have been completed and reviewed.
