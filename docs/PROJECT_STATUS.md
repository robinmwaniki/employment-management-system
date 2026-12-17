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
| #132 | Stable UUID public identifiers | Open; public UUID support and legacy-schema backfill are implemented. Complete the remaining endpoint/client acceptance inventory before closure. |
| #133 | Domain-oriented backend packages | Open; architecture and test taxonomy are documented, and employee/department package boundaries have ArchUnit guardrails. Incremental migration remains incomplete. |
| #135 | Documentation and production release gates | Open; provider-neutral deployment, smoke-test, rollback and production configuration documentation exists. Production startup validation is implemented; staging, backup/restore and release evidence remain outstanding. |
| #151 | Configurable access bundles and fine-grained permissions | Backend permission model, endpoint authorization matrix and frontend custom-role workspace support are implemented. Final cross-repository E2E verification remains; keep open until verified. |

The following previously tracked backend issues are closed and must not be described as open work: #128 (Reawap WhatsApp integration), #134 (PostgreSQL integration coverage), #178 (database migration portability), #179 (durable file storage), #136 (Liquibase migration), #85 (gateway entry point), #83 (capacity engineering), and #73 (React-only backend cutover).

## Permission implementation progress — issue #151

The backend authorization implementation is complete on `develop`. This includes the permission catalogue, built-in and custom access roles/bundles, additive permission composition, request-time revocation, disabled-account rejection, ownership and self-elevation protections, audit persistence, and deny-by-default handling for unmapped API routes.

PostgreSQL/Testcontainers route and audit coverage has been merged for the inventoried backend controller groups, including numeric and public-UUID aliases. Relevant merged work includes PRs #243, #245–#248, #251–#255, #257–#259, #261, #263–#268, #270–#281. Consult the individual PRs for detailed test evidence.

The React custom-role workspace access gap was fixed in [ems_frontend PR #124](https://github.com/robinmwaniki/ems_frontend/pull/124), which merged after frontend tests, type-check, lint, build, container and smoke checks passed. Users with explicit staff permissions can enter the staff workspace without being promoted to a legacy administrator or HR-manager role; self-service-only users remain outside it.

Issue #151 remains open for final cross-repository end-to-end workflow verification and any remaining acceptance-criteria gaps. Do not claim live browser parity from unit or API tests alone, and do not close the issue until the full workflow has been verified.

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
- Complete isolated staging/browser end-to-end verification of the custom-role and permission-aware React workflows under issue #151.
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
