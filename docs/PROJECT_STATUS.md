# Employee Management System — Project Status

**Overall status: IN PROGRESS**  
**Last updated: 2 January 2027**  
**Integration branch: develop**

## Project overview

The repository-boundary clarification in the root README was merged through PR #431 on 30 December 2026. The authorization acceptance reconciliation (PR #433) and project-status refresh (PR #434) were subsequently merged into `develop`; PR #434 passed the reported build/test, Docker image, Trivy and dependency/secret/configuration checks. The README now distinguishes this backend REST API from the separately maintained React frontend and gateway repository; in-repository gateway notes and local Compose support are not the separately deployed gateway source.

EMS consists of an API-only Spring MVC backend, a separately maintained React frontend and an independently deployable Spring Cloud Gateway. The backend remains authoritative for authentication, current account state, resource ownership and authorization.

## Current open backend issues

| Issue | Scope | Current status |
| --- | --- | --- |
| #132 | Stable UUID public identifiers | Open. Thirteen UUID-bearing tables have Liquibase backfill, uniqueness, non-null and database-generation coverage. Backend UUID routes and malformed/unknown UUID handling now include the employee-photo, staff-payslip, role-assignment and notification-mark-read lookups (PR #384), alongside public-UUID mutation validation (PR #383); both are merged into `develop`. Department service regression coverage for public-UUID lookup, missing UUIDs, update and delete was added in PR #429, squash-merged after the ordinary Code Test passed (370/370 tests). Frontend UUID caller migration ems_frontend#127 was merged into `Develop` on 24 December 2026, so the backend `develop` UUID contract and frontend caller changes are integrated on their respective development branches. Backend `master` has not been promoted to the matching contract; fresh-database/cutover and coordinated release acceptance remain open. |
| #133 | Domain-oriented backend packages | Open. Department and employee domain packages are established; PR #277 adds ArchUnit boundary guardrails. PRs #347, #348, #350, #360, #368, #371, #374, #377, #379, #386 and #388 are merged. These include payroll, report/dashboard, access administration, authentication and audit controller moves, plus company-profile service ownership. The access-administration application service and unit/integration test package migration (PR #390) is merged. The shared `com.ems.controller` package now retains only `MeController` as the cross-domain self-service composition boundary. Shared DTO/entity/mapper/repository/service packages and test-package alignment remain for incremental migration. Domain inventory PRs #412–#420 and the central inventory index/status updates #421–#422 are merged; the test-package layout inventory PR #423 is also merged. These inventories document the current package baseline without claiming full domain migrations. |
| #135 | Documentation and production release gates | Open. PR #250 added the provider-neutral isolated-staging runbook; PR #274 hardened production database-host validation and added production-profile configuration validation with unit coverage; PR #373 reconciled the observed Render service/branch topology and release boundaries; PR #380 refreshed the delivery record. The deployment runbook distinguishes the verified two-service Render topology from the intended three-component private-network topology. CI evidence remains distinct from external release evidence. Actual isolated staging, backup/restore, Liquibase cutover and release evidence remain outstanding.|
| #151 | Configurable access bundles and fine-grained permissions | Open. Backend permission enforcement, route matrices, additive multi-role permissions, audit persistence and PostgreSQL-backed allow/deny coverage are implemented and merged. Principal-bound self-service hardening is merged for performance (#328), photo (#329), employee profile (#332), notifications (#333), attendance (#335), leave (#336) and payroll (#337). Frontend permission-aware account/access-administration controls are merged in ems_frontend#121 and #123; custom-role navigation, login landing and stale-permission refresh are covered by #124 and #126. Frontend PR #137 is also merged into `Develop`; it fixes the staff dashboard permission redirect loop, adds a dedicated access-denied route/sign-out action, and adds staff/employee navigation regression tests. Backend PR #389 now enforces the shared HS256/`ems-api` token contract; gateway validation is in ems-gateway#57. The provider-neutral staging runbook now includes a dedicated access-control acceptance sequence for custom bundle/role lifecycle, additive permissions, immediate revocation, read-only mutation denial, built-in-role protection, final-administrator concurrency and audit evidence. This is a documented test plan only; it has not been executed against staging. Remaining gate: cross-repository browser/API workflow verification against a compatible isolated staging deployment and coordinated release. |
| #314 | Distributed login throttling and persistent account lockout | Open. PostgreSQL was selected for shared throttling state. PR #367 is merged into `develop`. It adds an additive Liquibase table, atomic account/client counters, HMAC-fingerprinted identifiers, trusted-proxy-aware client resolution and PostgreSQL multi-instance tests. Backend tests, PostgreSQL integration verification and the production Docker image build all passed on the merged PR head. Isolated multi-instance/proxy staging verification remains outstanding; no production promotion has occurred.|

PR #377, #379, #386, #388, #389 and #390 are merged into `develop`; PR #380 is merged and this status record now reflects the latest verified branch state. PR #386 and #389 passed Java 21 tests, required PostgreSQL Testcontainers suites, architecture tests where applicable and the production Docker image build before merge. The following previously tracked backend issues are closed and must not be described as open work: #128 (Reawap WhatsApp integration), #134 (PostgreSQL integration coverage), #178 (database migration portability), #179 (durable file storage), #136 (Liquibase migration), #85 (gateway entry point), #83 (capacity engineering), and #73 (React-only backend cutover).

## Authorization and security work merged into develop

| PR | Delivered coverage or change |
| --- | --- |
| #243 | Attendance check-out numeric and public-UUID route authorization |
| #244 | Lombok and annotation processor update to 1.18.48 |
| #245 | Leave read, approve, reject and cancel route aliases |
| #246 | Payroll read/delete route aliases |
| #247 | Employee read/delete route aliases |
| #248 | Employee directory authorization, malformed UUID 400 handling, unknown UUID 404 handling, and REST exception-advice scope fix |
| #251 | Access-role and user-role-assignment audit persistence |
| #253 | Department read/delete route aliases |
| #255 | Announcement read/delete permissions |
| #257 | Performance read/create/update/delete permissions |
| #259 | Department create/update permissions |
| #261 | Settings and audit-log read permissions |
| #263 | Report endpoint permission matrix |
| #264 | Additive permission union across multiple bundles and roles |
| #265 | Employee create/update/search permission matrix |
| #267 | Announcement create/update permission matrix |
| #268 | User-role revocation audit persistence |
| #270 | Complete access-administration read/mutation route matrix |
| #271 | Dashboard report permission |
| #273 | Access-bundle deletion audit persistence |
| #274 | Production database host validation for IPv4/IPv6 loopback, wildcard and localhost variants |
| #277 | ArchUnit guardrails for employee and department domain boundaries |
| #279 | User directory and account lifecycle numeric/public-UUID route matrix |
| #281 | Staff attendance check-in numeric/public-UUID request authorization |
| #284 | Attendance permission tests and authorization coverage |
| #285 | Access-administration service security |
| #289 | Department service-level permission enforcement |
| #290 | Attendance authorization test package alignment |
| #291 | Malformed and unknown user public UUID validation |
| #293 | Employee and attendance service-level authorization |
| #294 | Malformed and unknown attendance public UUID validation |
| #296 | Announcement service-level authorization |
| #300 | README package tree reconciled with the actual hybrid source layout |
| #302 | Malformed leave public UUID validation |
| #307 | Malformed access-bundle and access-role public UUID validation |
| #308 | Public UUID lookup validation for user, announcement, payroll and notification routes |
| #309 | Payroll service-level authorization |
| #310 | Leave service-level authorization |
| #312 | Notification service-level authorization for staff and employee-scoped operations |
| #313 | Malformed performance review and employee-history public UUID validation |

| #284 | Attendance permission tests and authorization coverage | Merged |
| #285 | Access-administration service security | Merged |
| #289 | Department service-level permission enforcement | Merged |
| #290 | Attendance authorization test package alignment | Merged |
| #291 | Malformed and unknown user public UUID validation | Merged |
| #293 | Employee and attendance service-level authorization | Merged |
| #294 | Malformed and unknown attendance public UUID validation | Merged |
| #296 | Announcement service-level authorization | Merged |
| #300 | README package tree reconciled with the actual hybrid source layout | Merged |
| #302 | Malformed leave public UUID validation | Merged |
| #307 | Malformed and unknown access-bundle and access-role public UUID validation | Merged; Code Test passed |
| #308 | Public UUID lookup validation for user, announcement, payroll and notification routes, including malformed notification UUIDs | Merged; Code Test passed |
| #309 | Payroll service-level authorization | Merged; Code Test passed |
| #310 | Leave service-level authorization | Merged; refreshed branch passed Code Test after adding explicit integration-test authentication |
| #312 | Notification service-level authorization for staff and employee-scoped operations | Merged; Code Test and Docker image build passed |
| #313 | Malformed performance review and employee-history public UUID validation | Merged; Code Test and Docker image build passed |
| #383 | Public UUID mutation validation regression coverage | Merged; full CI passed |
| #384 | Remaining public UUID resource lookup validation (employee photo, staff payslip, role assignment and notification mark-read) | Merged; Java 21, PostgreSQL Testcontainers and production Docker image checks passed |
| #328 | Performance self-service principal and employee-ownership binding | Merged; CI passed |
| #329 | Photo-service authorization and authenticated employee ownership | Merged; CI passed |
| #332 | Employee profile self-service principal binding | Merged; CI passed |
| #333 | Notification self-service principal binding | Merged; CI passed |
| #335 | Attendance self-service ownership bound to authenticated employee | Merged; CI passed |
| #336 | Leave self-service ownership bound to authenticated employee | Merged; CI passed |
| #337 | Payroll self-service detail and list ownership bound to authenticated employee | Merged; build/test, PostgreSQL integration verification and Docker image build passed |
| #347 | Payroll domain test-package organization | Merged; all required checks passed |
| #348 | Employee self-service photo response test organization | Merged; full PostgreSQL integration suite and Docker image build passed |
| #350 | Payroll PDF controller test-package organization | Merged; build/test, test results and Docker image build passed |
| #351 | Attendance and leave public UUID validation regression coverage | Merged into `develop`; CI passed |

The authorization endpoint matrix and model were refreshed in PR #280 and reconciled again in PR #433 on 30 December 2026. PR #433 records the deny-by-default unmatched `/api/**` policy, frontend PR #137 completion, and the remaining isolated cross-repository staging acceptance gate. The project-status/release record was reconciled in PR #260. The self-service ownership sequence now includes notification #333, attendance #335, leave #336 and payroll #337. The permission work remains incremental; issue #151 must not be closed solely because these PRs merged.

## Frontend delivery record

The separately maintained [ems_frontend](https://github.com/robinmwaniki/ems_frontend) repository contains the React client. Data Integrated branding is the approved client-facing identity.

Merged frontend permission work:
- PR #120: employee self-service notification and performance navigation guards.
- PR #121: permission-aware user account mutation controls.
- PR #123: permission-aware access administration read-only and mutation controls.
- PR #124: custom permission holders can enter the staff workspace without being promoted to ROLE_ADMIN or ROLE_HR_MANAGER; dashboard, company-profile and system-log routes now use their corresponding permissions.
- PR #126: custom staff-permission holders are routed to the staff workspace after login, and a 403 triggers an authoritative `/api/auth/me` refresh so revoked permissions do not remain stale in the client.

Frontend issue #5 (privacy-safe Sentry monitoring) remains open only for external verification of a controlled non-production event and source-map upload/symbolication. The application integration, privacy scrubbing, error boundary, replay-disabled defaults and source-map build workflow have been implemented. That external verification requires the dedicated test DSN and Sentry upload secrets; do not invent or expose credentials.

Frontend release PR #31 remains a draft. Its production deployment, frontend-to-backend connectivity, authentication, CORS, browser workflow and monitoring gates must be verified before promotion to main.

## Gateway delivery record

The independently maintained [ems-gateway](https://github.com/robinmwaniki/ems-gateway) repository has a new open P1 issue #56 to reconcile its Keycloak JWT validation contract with the backend's HMAC JWT contract before production traffic is routed through the gateway. The connected Render account currently deploys the backend directly from `master` and the frontend from `Develop`; no gateway service is deployed there. The mismatch is therefore a pre-deployment integration blocker, not evidence of a current Render login outage.

Previously tracked gateway issues #4 (discovery-based load balancing), #13 (aggregated OpenAPI documentation), #16 (safe route-specific caching), #51 (streamed oversized request response test) and #52 (Finance upstream authentication contract) are closed.

## Remaining work and release gates

- Complete the stable public UUID endpoint/client acceptance inventory under issue #132. Frontend PR ems_frontend#127 merged into `Develop` on 24 December 2026, completing the tracked client-source migration. This does not establish deployed backend `master` compatibility: the backend production branch remains behind the documented UUID contract, so verify the live client/backend contract and approve a coordinated backend release before treating production migration as complete.
- Continue migrating remaining backend domains incrementally under issue #133; Department is the reference implementation, not a reason to move all packages in one change.
- Complete backend/frontend end-to-end custom-role workflows and any remaining ownership/service-level edge cases under issue #151.
- Complete external Sentry event-ingestion and source-map verification for frontend issue #5 when the required non-production credentials are configured.
- Rehearse the Flyway V7 to Liquibase cutover against an isolated, production-like database copy; verify backup, restore and failure recovery.
- Complete gateway/React staging integration, browser workflow parity and measured capacity testing before production release.

Backend release PR #177 and frontend release PR #31 remain drafts. Do not merge either or promote develop to master / main without an explicit release decision.

## Delivery rules

1. Feature work targets develop; do not promote to master or main without an explicit release decision.
2. Use one focused branch and pull request per coherent change; combine related issues only when they share the same repository and can be validated together.
3. Require all applicable CI, integration-test and Docker checks to pass before merge.
4. Never run tests against production or modify production data during development.
5. Keep secrets in host-managed secret storage; never commit credentials or expose them to React.
6. Update this document and the root README after meaningful deliveries.
7. Keep the project marked IN PROGRESS until external release gates have evidence and are reviewed.
