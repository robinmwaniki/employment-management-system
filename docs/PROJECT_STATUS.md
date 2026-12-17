# Employee Management System — Project Status

**Overall status: IN PROGRESS**  
**Last updated: 17 December 2026**  
**Integration branch: `develop`**

## Project overview

EMS consists of an API-only Spring MVC backend, a separately maintained React frontend and an independently deployable reactive Spring Cloud Gateway. The backend remains authoritative for authentication, current account state, resource ownership and authorization.

## Current open backend issues

The following are the open backend issues confirmed during the 17 December 2026 repository audit:

| Issue | Scope | Current status |
| --- | --- | --- |
| #132 | Stable UUID public identifiers | Open; public UUID support and legacy-schema backfill are covered. PR #248 verifies malformed employee UUIDs return 400 and unknown valid UUIDs return 404; complete the remaining endpoint/client acceptance inventory before closure. |
| #133 | Domain-oriented backend packages | Open; architecture and test taxonomy are documented. Department and employee domain packages exist. PR #277 adds ArchUnit guardrails for their package boundaries; incremental migration remains incomplete. |
| #135 | Documentation and production release gates | Open; production configuration validation and release documentation exist. PR #274 extends loopback-host rejection to alternate IPv4/IPv6 encodings; staging, backup/restore and release evidence remain outstanding. |
| #151 | Configurable access bundles and fine-grained permissions | Open; permission catalogue, built-in bundles/roles, assignments and authority loading exist. Route-level tests and audit persistence coverage are being extended; remaining work includes the access-administration route matrix, any uncovered ownership cases and complete frontend workflow verification. Role revocation and bundle deletion audit persistence have been added in PRs #268 and #273. |

The following previously tracked backend issues are closed and must not be described as open work: #128 (Reawap WhatsApp integration), #134 (PostgreSQL integration coverage), #178 (database migration portability), #179 (durable file storage), #136 (Liquibase migration), #85 (gateway entry point), #83 (capacity engineering), and #73 (React-only backend cutover).

## Permission implementation progress — issue #151

The following changes are already merged into `develop`:

- PR #243: PostgreSQL-backed authorization coverage for numeric and public-UUID attendance check-out routes.
- PR #244: Lombok and annotation processor update to 1.18.48; the superseded Dependabot PR #187 was closed.

The following focused authorization test PRs are currently open against `develop`:

| PR | Coverage | Current state |
| --- | --- | --- |
| #243 | Attendance check-out route aliases | Merged after Maven/PostgreSQL integration tests and Docker image build passed. |
| #245 | Leave read, approve, reject and cancel route aliases | Merged after required CI passed. |
| #246 | Payroll read/delete route aliases | Merged after required CI passed. |
| #247 | Employee read/delete route aliases | Merged after Maven/PostgreSQL integration tests and Docker image build passed. |
| #248 | Employee directory read routes and REST exception-advice scope | Merged after Maven/PostgreSQL tests and Docker image build passed; malformed UUID returns 400 and unknown valid UUID returns 404. |
| #251 | Access-role and user-role-assignment audit persistence | Merged after Maven/PostgreSQL and Docker checks passed. |
| #253 | Department read/delete route aliases | Merged after Maven/PostgreSQL and Docker checks passed. |
| #255 | Announcement read/delete route permissions | Merged after Maven/PostgreSQL tests and Docker image build passed. |
| #257 | Performance read/create/update/delete route permissions | Merged after Maven/PostgreSQL tests and Docker image build passed. |
| #259 | Department create/update permission routes | Merged after Maven/PostgreSQL tests and Docker image build passed. |
| #261 | Settings and audit read permission routes | Merged after Maven/PostgreSQL tests and Docker image build passed. |
| #263 | Report permission routes | Merged after Maven/PostgreSQL tests and Docker image build passed. |
| #264 | Additive permissions across multiple bundles and roles | Merged after Maven/PostgreSQL tests and Docker image build passed. |
| #265 | Employee create/update/search permission routes | Merged after Maven/PostgreSQL tests and Docker image build passed. |
| #267 | Announcement create/update permission routes | Merged after Maven/PostgreSQL tests and Docker image build passed. |
| #268 | User-role revocation audit persistence | Merged after Maven/PostgreSQL tests and Docker image build passed. |
| #270 | Access administration read/mutation route matrix | Open; corrected fixture passed Maven/PostgreSQL tests; Docker image build is running. |
| #271 | Dashboard report permission | Merged after Maven/PostgreSQL tests and Docker image build passed. |
| #277 | Employee and department architecture boundaries | Open; fresh Maven/PostgreSQL and Docker validation is running on the latest `develop` baseline. |
| #273 | Access-bundle deletion audit persistence | Merged after Maven/PostgreSQL tests and Docker image build passed. |
| #274 | Production DB host validation | Open; alternate numeric IPv4/IPv6 and localhost host-form validation added; CI pending. |

These PRs are separate incremental coverage changes, not completion of issue #151. Re-check current CI, reviews and mergeability before merging. Do not close #151 until its full acceptance criteria are implemented and verified.

## Gateway delivery record

The independently maintained [ems-gateway](https://github.com/robinmwaniki/ems-gateway) repository had no open issues or open pull requests at the time of this audit. Its previously tracked issues #4 (discovery-based load balancing), #13 (aggregated OpenAPI documentation), #16 (safe route-specific caching), #51 (streamed oversized request response test) and #52 (Finance upstream authentication contract) are closed.

Do not carry forward older gateway issue states from historical project-status notes without checking the current gateway repository. Gateway issue closure is not, by itself, evidence that production deployment or end-to-end staging verification has been completed.

## Frontend delivery record

The separately maintained [ems_frontend](https://github.com/robinmwaniki/ems_frontend) repository contains the React client. Data Integrated branding is the approved client-facing identity.

Frontend issue #5 (privacy-safe Sentry monitoring) remains open only for external verification of a controlled non-production event and source-map upload/symbolication. The application integration, privacy scrubbing, error boundary, replay-disabled defaults and source-map build workflow have been implemented in earlier merged PRs. That external verification requires the dedicated test DSN and Sentry upload secrets; do not invent or expose credentials.

Frontend release PR #31 remains a draft. Its production deployment, frontend-to-backend connectivity, authentication, CORS, browser workflow and monitoring gates must be verified before promotion to `main`.

## Remaining work and release gates

The provider-neutral deployment and isolated-staging smoke-test runbook was added in PR #250 and merged to `develop`. This documents the release procedure; no staging or production deployment is claimed by that documentation change.

- Complete stable public UUID identifier acceptance criteria under issue #132.
- Migrate one low-risk domain and its tests as the reference implementation under issue #133; do not move all packages in one change.
- Complete documentation reconciliation and verify production configuration guardrails under issue #135.
- Complete backend permission enforcement, revocation, audit logging, frontend integration and security test coverage under issue #151.
- Complete external Sentry event-ingestion and source-map verification for frontend issue #5 when the required non-production credentials are configured.
- Rehearse the Flyway V7 to Liquibase cutover against an isolated, production-like database copy; verify backup, restore and failure recovery.
- Complete gateway/React staging integration, browser workflow parity and measured capacity testing before production release.

## Delivery rules

1. Feature work targets `develop`; do not promote to `master` or `main` without an explicit release decision.
2. Use one focused branch and pull request per coherent change; combine related issues only when they share the same repository and can be validated together.
3. Require all applicable CI, integration-test and Docker checks to pass before merge.
4. Never run tests against production or modify production data during development.
5. Keep secrets in host-managed secret storage; never commit credentials or expose them to React.
6. Update this document and the root README after meaningful deliveries.
7. Keep the project marked IN PROGRESS until external release gates have evidence and are reviewed.
