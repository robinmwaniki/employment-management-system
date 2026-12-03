# Employee Management System — Project Status

**Overall status: IN PROGRESS**  
**Last updated: 3 December 2026**  
**Integration branch: `develop`**

## Project overview

EMS consists of an API-only Spring MVC backend, a separately maintained React frontend and an independently deployable reactive Spring Cloud Gateway. The backend remains authoritative for authentication, current account state, resource ownership and authorization.

## Backend delivery updates

| Delivery | Status | Evidence / notes |
| --- | --- | --- |
| React-only backend cutover | Merged to `develop` | PR #131; Thymeleaf runtime retired from the backend |
| Liquibase migration engine | Merged to `develop` | PR #137; replaces Flyway runtime, retains legacy Flyway history for cutover audit |
| PostgreSQL migration tests | Included in Liquibase PR | PR #137 CI reported 95 passing tests and successful Docker image build |
| Production deployment/cutover | Not verified | Requires isolated staging rehearsal, backup/restore validation and operator review |

## Gateway delivery record

The gateway is a separate WebFlux application under `gateway/`. The following milestones were recorded in the previous project-status update; verify current issue/PR state before treating any pending item as active work.

| Issue | Scope | Previously recorded status |
| --- | --- | --- |
| #18–#21 | Gateway foundation, routing, correlation IDs, JWT and role authorization | Completed |
| #22 | CORS and secure response headers | Completed — PR #44 |
| #23 | Standardized gateway errors | Completed — PR #41 |
| #24 | Redis-backed rate limiting | Completed — PR #47 |
| #25 | Resilience4j circuit breakers, timeouts and safe retries | Completed — PR #49 |
| #27 | Health probes and Micrometer metrics | Completed — PR #50 |
| #28 | Distributed tracing | Previously recorded as in progress |
| #29–#31 | Prometheus/Grafana, Sentry and OpenAPI | Previously recorded as planned |
| #32 | Gateway containerization/deployment documentation | Previously recorded as on hold |
| #33 | Gateway end-to-end, security and performance verification | Completed — PR #52 |

## Remaining work and release gates

- Rehearse the Flyway V7 to Liquibase cutover against an isolated, production-like database copy; verify backup, restore and failure recovery.
- Expand PostgreSQL-backed integration coverage for the HR workflows listed in issue #134.
- Complete documentation and automated production configuration validation under issue #135.
- Complete stable public UUID identifiers under issue #132.
- Evaluate domain-oriented package organization under issue #133.
- Obtain the official Reawap API contract before implementing the WhatsApp adapter under issue #128.
- Keep the isolated demo environment under issue #88 blocked until hosting and database resources are explicitly approved.
- Complete gateway/React staging integration, browser workflow parity and measured capacity testing before production release.

## Delivery rules

1. Feature work targets `develop`; do not promote to `master` without an explicit release decision.
2. Use one focused branch and pull request per coherent change; avoid duplicate PRs.
3. Require all applicable CI, integration-test and Docker checks to pass before merge.
4. Never run tests against production or modify production data during development.
5. Keep secrets in host-managed secret storage; never commit credentials or expose them to React.
6. Update this document and the root README after meaningful deliveries.
7. Keep the project marked IN PROGRESS until the external release gates have evidence and are reviewed.
