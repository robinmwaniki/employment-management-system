# Provider-neutral deployment and release smoke tests

**Status: operational runbook; not evidence of a production deployment.**  
**Last reviewed: 17 December 2026**

This guide describes runtime requirements and a manual smoke-test sequence for an isolated staging environment. It does not authorize a production cutover. Keep EMS marked **IN PROGRESS** until release evidence is recorded and reviewed.

## Deployment topology

EMS is split into three independently deployable components:

1. React frontend (ems_frontend).
2. Reactive Spring Cloud Gateway (ems-gateway).
3. Spring MVC backend (employment-management-system).

The browser should call the gateway. The gateway validates incoming JWTs and forwards requests to the backend over a private network. The backend remains authoritative for authentication, account state, resource ownership and permission enforcement.

### Required platform capabilities

| Component | Requirement | Reason |
|---|---|---|
| Frontend | Static hosting with HTTPS and a configured gateway API origin | Browser assets must not contain backend secrets or call an unverified backend origin directly. |
| Gateway | Container runtime, HTTPS ingress, private backend egress, health probes and configurable replicas | The gateway is the single public API entry point; upstream traffic must use the private network. |
| Backend | Java 21 container runtime, private ingress from the gateway, graceful shutdown and health probes | Business rules and authorization remain server-side. |
| PostgreSQL | Persistent managed or self-hosted PostgreSQL, TLS-enforced JDBC connections, backup and tested restore | Stores employee, payroll and other business records. Production `DB_URL` must explicitly set `sslmode=require`, `verify-ca` or `verify-full`; opportunistic/default `prefer` and `disable` are rejected. |
| Redis | Private managed Redis reachable by gateway instances | Shared rate-limit and resilience state must work across replicas. |
| Secrets | Host-managed secret store | Holds database credentials, JWT signing key, gateway management key, SMTP credentials and optional Sentry DSN. |
| Observability | Centralized logs/metrics, correlation IDs, alert ownership and retention controls | Supports incident response without logging employee data, tokens or payroll payloads. |

Do not expose PostgreSQL, Redis, Actuator internals or gateway management endpoints publicly. Use exact HTTPS CORS origins; never use wildcard origins with credentials. Do not put JWT keys, database passwords, SMTP credentials or gateway management keys in React VITE variables or container images.

## Provider verification status

| Deployment option | Evidence currently recorded | Status |
|---|---|---|
| Docker image build | Backend and gateway Docker build checks run in their CI workflows. | **Verified build only**; this does not prove a deployed multi-service topology. |
| Local Docker Compose | Repository includes a Compose development stack for backend dependencies and the gateway/Redis topology. | **Local development path documented**; not a production deployment. |
| Render | The connected account has an `ems-frontend` service auto-deploying from `Develop` and an `ems-backend` service auto-deploying from `master`; no `ems-gateway` service is present. The current topology therefore does not demonstrate the required frontend → gateway → private backend path. Render Free web services also cannot provide the required private gateway-to-backend networking. | **Observed branch/service mapping only; not verified for the required three-component production topology.** |
| AWS ECS/Fargate, Kubernetes, Azure Container Apps or another OCI platform | Technically plausible if the platform supplies the capabilities in the table above. | **Theoretical only**; no current end-to-end deployment evidence is recorded. |

### Observed Render branch and service mapping (17 December 2026)

The connected Render account was inspected and showed:

- `ems-frontend` auto-deploys from the case-sensitive `Develop` branch.
- `ems-backend` auto-deploys from `master`.
- No `ems-gateway` service is present in that connected account.

This is not a verified production topology for the documented three-component architecture. Treat merges to frontend `Develop` as production-affecting and backend `master` as the production release branch. Do not merge frontend changes to `Develop` or promote backend changes to `master` without explicit release approval and a coordinated compatibility check. In particular, the frontend's permission and public-UUID contract must not be assumed compatible with the deployed backend `master` revision.

A provider is not verified because it can run a Docker image. Verification requires frontend, gateway, backend, Redis and PostgreSQL to work together with private upstream networking, secrets, health checks, TLS, migration and recovery procedures, and browser workflow tests.

## Configuration and release sequence

1. Select an environment with private gateway-to-backend networking and a documented database connection budget.
2. Provision PostgreSQL and Redis. Configure backups, retention and restore access before deploying application containers.
3. Build immutable images from reviewed commits. Record source commit SHA and image digest for each component.
4. Supply secrets through the host secret manager. Backend and gateway must use the same JWT signing key; the gateway management key must be separate.
5. Configure the backend production profile and exact frontend CORS origin. Keep Swagger disabled in production.
6. Deploy the backend privately and verify health/readiness probes.
7. Apply Liquibase migrations using the documented single-runner procedure. For the Flyway-to-Liquibase cutover, follow DATABASE_MIGRATIONS.md; CI migration tests do not authorize a live database cutover.
8. Deploy Redis and the gateway privately, configure its backend destination and confirm it can reach the backend without exposing the backend publicly.
9. Deploy the React frontend with the gateway URL as its API origin. Do not place credentials in frontend environment variables.
10. Run the staging smoke tests below, record evidence and resolve failures before considering a production release.

## Staging smoke-test checklist

### Safety preconditions

- Run only against an isolated staging environment with synthetic test identities and records.
- Never run write/delete steps against production or a real employee/payroll database.
- Create a uniquely prefixed test employee and record its public UUID for cleanup.
- Use separate ADMIN/HR_MANAGER and EMPLOYEE test accounts with the intended access bundles.
- Keep bearer tokens and passwords out of terminal transcripts, shell history, CI logs and issue comments. Do not enable shell tracing.
- Record environment name, source commit, image digests, test time, operator and pass/fail outcome. Do not record credentials or real employee data.

### 1. Health and routing

Set API_BASE to the private backend URL reachable from the staging runner and GATEWAY_BASE to the public HTTPS gateway URL.

    curl --fail --silent --show-error "$API_BASE/actuator/health"
    curl --fail --silent --show-error "$API_BASE/actuator/health/liveness"
    curl --fail --silent --show-error "$API_BASE/actuator/health/readiness"
    curl --fail --silent --show-error "$GATEWAY_BASE/livez"

Expected: HTTP 200 and safe health status. Do not expose detailed health component data publicly.

### 2. Login and current identity

The login contract is POST /api/auth/login with username and password; the response contains accessToken.

    curl --fail --silent --show-error \
      -H 'Content-Type: application/json' \
      -d '{"username":"<staging-user>","password":"<entered-securely>"}' \
      "$GATEWAY_BASE/api/auth/login"

Store the returned token in a protected shell variable or secret-aware test runner, not in a committed file. Then call:

    curl --fail --silent --show-error \
      -H "Authorization: Bearer $TOKEN" \
      "$GATEWAY_BASE/api/auth/me"

Expected: HTTP 200, correct synthetic user identity, role and server-derived permission list. Confirm that the same request without a token returns 401.

### 3. Role and permission enforcement

- With an HR test identity holding employee.read, GET /api/employees should return 200.
- With an EMPLOYEE identity that lacks global employee.read, the same route should return 403.
- With no token, the same route should return 401.
- With a user holding payroll.read, GET /api/payroll should return 200; a user with only payroll.self.read must not gain access to the global payroll list.
- Verify permission revocation by removing a test user's bundle grant and repeating the request with the same unexpired token; the next request must be denied.

Use the exact test-user bundles recorded in the staging test plan. Do not rely on frontend navigation hiding as proof of authorization.

### 4. Employee CRUD

Using a synthetic department public UUID and an HR test identity with the required employee permissions:

1. Create a uniquely prefixed employee using POST /api/employees with firstName, lastName, email, phoneNumber, positive salary, hireDate, and exactly one department identifier (departmentPublicId or legacy departmentId).
2. Confirm the response includes a stable publicId.
3. Read the record using GET /api/employees/public/{publicId}.
4. Update a non-sensitive test field using PUT /api/employees/public/{publicId}.
5. Confirm a read-only identity receives 403 for update and delete.
6. Delete the synthetic record using DELETE /api/employees/public/{publicId} after downstream tests are complete.

Expected: authorized operations succeed; unauthorized and unauthenticated operations return 403 and 401. Confirm the record is removed and no unrelated employee record changed.

### 5. Leave workflow

Use a synthetic employee and a valid staging date range:

1. Submit a leave request through POST /api/leaves using employeePublicId, leaveType (for example ANNUAL), startDate, endDate and reason.
2. Read it using GET /api/leaves/public/{publicId}.
3. Approve or reject it with an HR identity holding leave.approve.
4. Verify a user with only leave.read cannot approve/reject and a user without the required grant receives 403.
5. If cancellation is part of the scenario, verify it requires leave.manage and is recorded according to the application's audit behavior.

Expected: only the intended synthetic leave record changes. Check final status through the API and confirm the action is attributable to the correct actor.

### 6. Payroll read and write

Use a synthetic employee with a known test salary and an unused payroll month:

1. Generate a payroll record using POST /api/payroll with employeePublicId, payrollMonth (YYYY-MM), allowance/bonus/deduction fields and residentTaxpayer.
2. Read it using GET /api/payroll/public/{publicId}.
3. Update a non-sensitive test allowance using PUT /api/payroll/public/{publicId} with a user holding payroll.manage.
4. Confirm a user with only payroll.read cannot update or delete the record.
5. Verify the employee can access only their own payroll through GET /api/me/payroll and the matching payslip endpoint.
6. Remove the synthetic payroll record only after its read/update checks have completed and only if the staging test plan requires cleanup.

Expected: payroll calculations and statutory fields are returned by the backend; no client-supplied net salary or role is trusted. Verify numeric and UUID compatibility routes where enabled.

### 7. Gateway and browser path

- Repeat login, /api/auth/me, employee read, leave read and payroll read through the gateway URL.
- Confirm correlation IDs are present in responses and trace context is propagated.
- Confirm the browser makes API requests to the gateway, not directly to the backend origin.
- Verify exact CORS origin behavior, 401/403 handling, payload-size rejection, rate limiting and upstream timeout/circuit-breaker responses.
- Verify multipart employee photo upload and binary payslip download through the gateway using synthetic test data.
- Confirm the backend is not reachable directly from the public internet.

### 8. Configurable access bundles, roles and administrator safeguards

Run this sequence with synthetic accounts only. Use an administrator identity with `access.read`, `access.manage`, `user.read` and `user.manage` as appropriate; do not use a real employee account.

1. Read the permission catalog with `GET /api/access/permissions`, then read configured bundles and roles with `GET /api/access/bundles` and `GET /api/access/roles`.
2. Create a disposable least-privilege custom bundle with `POST /api/access/bundles`. Read it using `GET /api/access/bundles/by-public-id/{publicId}`.
3. Create a disposable custom role with `POST /api/access/roles`, referencing that bundle. Read it using `GET /api/access/roles/by-public-id/{publicId}`.
4. Assign the role to a disposable user using `PUT /api/access/users/{userPublicId}/roles`. Verify with `GET /api/access/users/{userPublicId}/roles` and `GET /api/auth/me` for that user.
5. With a user assigned two roles, verify effective permissions are the union of their grants and contain no permission absent from both roles.
6. Revoke one role and repeat the protected API request using the same still-valid access token. Confirm the backend uses authoritative account state and denies access when the removed role was the only grant.
7. Attempt bundle/role create, update, assign and delete operations with a read-only identity. Each mutation must return 403. Confirm built-in bundles and roles cannot be modified or deleted.
8. Verify an administrator cannot disable or remove the final enabled administrator. Exercise concurrent final-administrator changes with two synthetic administrator sessions and confirm the database-backed invariant prevents both from removing the last enabled administrator.
9. Confirm assignments, revocations and bundle/role mutations produce the expected audit events without storing passwords, bearer tokens or credentials.
10. Remove only disposable custom roles/bundles after unassigning them, and remove synthetic accounts only after all checks finish.

Expected: the backend is authoritative for every decision; hidden frontend controls are not proof of authorization. Record HTTP outcomes, synthetic test identifiers and correlation IDs only. Never include tokens, passwords or real employee data.

## Evidence record

For each run, attach a redacted record containing:

- Environment and deployment provider.
- Source commit and image digests for frontend, gateway and backend.
- Database major version and migration state (never credentials).
- Test date/time and operator.
- Each checklist step's HTTP status, pass/fail result and a correlation ID.
- Any defect, owner, remediation PR and retest result.
- Backup/restore evidence and rollback decision.

Do not attach JWTs, passwords, database URLs, employee records, payroll values, CVs, photos or biometric data.

## Release gate

A green CI run or successful Docker image build is not production evidence. Keep the system **IN PROGRESS** until an isolated staging deployment has passed the applicable smoke tests, backup/restore is verified, gateway private networking and browser routing are proven, and an authorized release owner has reviewed the evidence and rollback plan.
