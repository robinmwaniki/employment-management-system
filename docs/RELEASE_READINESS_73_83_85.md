# Release readiness: gateway, capacity and React cutover

**Status: IN PROGRESS — no production cutover is authorized by this document.**

This record coordinates the remaining acceptance gates for issues #85, #83 and #73. It deliberately separates code that can be verified in CI from work that requires an isolated staging environment, hosting decisions or browser-level tests.

## Issue #85 — single public API entry point

The existing `gateway/` module is the selected gateway. Do not create or deploy a second gateway, and do not point the React frontend at an unverified gateway URL.

### Code/CI gate

- [x] Standalone reactive gateway module and Docker image.
- [x] Explicit routes for the EMS API areas, including employee self-service.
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

**Hosting constraint:** the current backend is documented as a Render Free web service. Render Free web services cannot receive private-network traffic, so the strict private-upstream requirement cannot be met by simply adding a gateway while retaining that backend plan. A hosting/resource decision is required. Do not silently downgrade the requirement to a publicly reachable backend.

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
- [ ] Publish the highest measured capacity and limitations. Never extrapolate a million-user result from a five-VU smoke test.

Do not run stress tests against production or public Render services. Do not disable authorization or rate limits to improve benchmark numbers.

## Issue #73 — React-only UI and Thymeleaf retirement

The backend already has broad JWT/MockMvc integration coverage for employee ownership and staff role boundaries. That is necessary but not equivalent to browser-driven end-to-end verification.

### Verified backend coverage

- [x] JWT bearer filter and role boundary tests.
- [x] Employee ownership tests for payroll, leave, attendance, notifications, profile and other self-service areas.
- [x] Payslip response contract and statutory report/CSV authorization tests.
- [x] Staff user lifecycle, photo and notification API tests.

### Remaining parity and release gate

- [ ] Run browser-driven React-to-backend E2E tests against an isolated non-production deployment for every staff and employee workflow.
- [ ] Verify validation/error behavior, employee photo upload/display, profile updates, payroll CRUD, PDF downloads, user lifecycle, notifications and role-specific screens.
- [ ] Inventory every remaining `com.ems.web` page handler and Thymeleaf template; map it to a verified React workflow and REST contract.
- [ ] Verify the production deployment and rollback plan without changing the live `master` branch as part of this development PR.
- [ ] Only after parity evidence is reviewed, remove page controllers/templates, session/form-login security and the Thymeleaf dependency in a separate, narrowly scoped PR.
- [ ] Confirm the backend remains stateless for API traffic and all existing JWT ownership/authorization tests pass after the removal.

**Do not remove Thymeleaf in this change.** The legacy web filter chain still serves real routes, and source-level React/API mapping does not prove browser workflow parity.

## Database pool tuning

The backend Hikari settings are environment-configurable:

| Variable | Default | Guidance |
| --- | ---: | --- |
| `DB_POOL_SIZE` | 10 | Maximum connections per backend instance. Multiply by maximum replica count before comparing with the database connection budget. |
| `DB_MIN_IDLE` | 2 | Idle connections retained per instance. |
| `DB_CONNECTION_TIMEOUT_MS` | 20000 | Maximum wait for a connection. |
| `DB_VALIDATION_TIMEOUT_MS` | 5000 | Must remain below the connection timeout. |
| `DB_IDLE_TIMEOUT_MS` | 600000 | Applies when the pool can shrink below its maximum size. |
| `DB_MAX_LIFETIME_MS` | 1500000 | Keep below the database/proxy connection lifetime. |
| `DB_KEEPALIVE_TIME_MS` | 300000 | Must be lower than max lifetime. |
| `DB_LEAK_DETECTION_THRESHOLD_MS` | 0 | Disabled by default; use temporarily during diagnosis, not as a substitute for fixing leaks. |

Pool sizing is a per-instance setting. For example, three backend replicas with a maximum pool size of ten can consume up to thirty backend database connections, before accounting for migrations, administration and other applications. The right value must come from the actual PostgreSQL connection budget and measured pool wait time.

## Merge and closure policy

- All code changes target `develop`; `master` and production remain untouched.
- CI and Docker builds must pass before merge.
- Development-phase issue tracking is closed by the React-only cutover PR after the Thymeleaf retirement and API-only security changes pass CI.
- The separate testing phase must still deploy and verify the gateway, exercise complete React browser workflows, and collect distributed load-test measurements.
- A passing unit/integration CI run does not represent live-deployment or capacity-test evidence.


## React-only cutover (development phase)

The Thymeleaf UI retirement is implemented in the React-only cutover PR: the backend is API-only, the legacy `com.ems.web` page controllers and templates are removed, the Thymeleaf starter is removed, and the remaining security chain is stateless JWT with a deny-by-default rule for non-API routes. The React frontend remains the only user interface.

Gateway deployment, private upstream networking, live browser workflow verification, and measured distributed capacity are assigned to the dedicated testing phase. Closing the development issues does not represent a claim that those live deployment or capacity tests have already passed.
