# Employee Management System — Project Status

**Overall status: IN PROGRESS**  
**Last updated: 16 December 2026**  
**Integration branch: `develop`**

## Project overview

EMS consists of an API-only Spring MVC backend, a separately maintained React frontend and an independently deployable reactive Spring Cloud Gateway. The backend remains authoritative for authentication, current account state, resource ownership and authorization.

## Backend delivery updates

| Delivery | Status | Evidence / notes |
| --- | --- | --- |
| React-only backend cutover | Merged to `develop` | PR #131; Thymeleaf runtime retired from the backend |
| Liquibase migration engine | Merged to `develop` | PR #137; replaces Flyway runtime and retains legacy Flyway history for cutover audit |
| PostgreSQL migration tests | Included in Liquibase delivery | PR #137 CI reported 95 passing tests and successful Docker image build; see issue #134 for remaining coverage |
| Public UUID identifiers | Implemented on `develop`, acceptance verification pending | Employee, Department, User and access-control entities have public UUID support; issue #132 remains open until endpoint/migration coverage is verified |
| Permission bundles | Partially implemented on `develop` | Permission catalogue, built-in bundles/roles, user-role assignments and authority loading exist; issue #151 remains open for complete endpoint enforcement, revocation semantics, audit logging, UI and security test matrix |
| Domain package organization | Not started as a broad migration | Keep the modular-monolith migration incremental; issue #133 remains open |
| Production database cutover | Not verified | Requires isolated staging rehearsal, backup/restore validation and operator review |

## Gateway delivery record

The gateway is a separate WebFlux application in [ems-gateway](https://github.com/robinmwaniki/ems-gateway). Do not infer issue completion from older project-status entries: verify the current PR and CI state.

| Issue | Scope | Current status |
| --- | --- | --- |
| #4 | Discovery-based load balancing and resilient upstream routing | In progress; PR #47 addresses HTTP 5xx circuit-breaker accounting and recovery behavior. The latest CI run failed because Spring Cloud Gateway's open-breaker `ServiceUnavailableException` was mapped to 500. A follow-up handler fix is committed; its new CI result is not yet available. Discovery-based routing and multi-instance tests remain outstanding. |
| #13 | Aggregated OpenAPI documentation | Open |
| #16 | Safe route-specific caching | Open |

Earlier gateway milestones for JWT validation, CORS, standardized errors, Redis rate limiting, metrics and tracing should be checked against their merged PRs before being treated as release evidence.

## Frontend delivery record

The separately maintained [ems_frontend](https://github.com/robinmwaniki/ems_frontend) repository contains the React client. Data Integrated branding is the approved client-facing identity. The frontend release PR remains subject to its own deployment, authentication, monitoring and browser workflow gates; see [PR #31](https://github.com/robinmwaniki/ems_frontend/pull/31).

## Remaining work and release gates

- Rehearse the Flyway V7 to Liquibase cutover against an isolated, production-like database copy; verify backup, restore and failure recovery.
- Expand PostgreSQL-backed integration coverage for the HR workflows listed in issue #134.
- Complete documentation and automated production configuration validation under issue #135.
- Complete stable public UUID identifier acceptance criteria under issue #132.
- Complete backend permission enforcement, revocation, audit logging, frontend integration and security test coverage under issue #151.
- Migrate one low-risk domain and its tests as the reference implementation under issue #133; do not move all packages in one change.
- Obtain the official Reawap API contract before implementing the WhatsApp adapter under issue #128.
- Complete gateway discovery-based routing, resilient recovery and OpenAPI work under issues #4 and #13.
- Keep the isolated demo environment under issue #88 blocked until hosting and database resources are explicitly approved.
- Complete gateway/React staging integration, browser workflow parity and measured capacity testing before production release.

## Delivery rules

1. Feature work targets `develop`; do not promote to `master` without an explicit release decision.
2. Use one focused branch and pull request per coherent change; combine related issues only when they share the same repository and can be validated together.
3. Require all applicable CI, integration-test and Docker checks to pass before merge.
4. Never run tests against production or modify production data during development.
5. Keep secrets in host-managed secret storage; never commit credentials or expose them to React.
6. Update this document and the root README after meaningful deliveries.
7. Keep the project marked IN PROGRESS until external release gates have evidence and are reviewed.
