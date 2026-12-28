# Public UUID endpoint and entity inventory

**Scope:** backend `develop` source after the UUID route, request-payload and access-control UUID migrations. This is an implementation inventory, not a claim that every API client has migrated.

## Identifier policy

- Public UUIDs identify resources; they are never credentials, JWT claims, or permission grants.
- Keep existing BIGINT primary keys and foreign keys as internal persistence identifiers.
- Keep numeric routes and request fields during the compatibility period.
- For mutable resources, UUID and numeric routes must delegate to the same service operation so validation, ownership checks, authorization, state transitions, audit logging and notifications remain identical.
- A UUID-backed entity does not have a complete public UUID API until its response contract, lookup route, mutation routes (where applicable), and invalid/unknown UUID behavior are covered.

## Resource inventory

| Resource / entity | Persistence identifier | Public UUID model | UUID route coverage on `develop` | Remaining work |
|---|---|---|---|---|
| Employee | BIGINT + `public_id` | `BaseEntity` | GET, PUT, DELETE `/api/employees/public/{publicId}`; list/search remain collection routes | Verify every response DTO and invalid/unknown UUID behavior; confirm merged frontend callers use the UUID contract |
| Department | BIGINT + `public_id` | `BaseEntity` | GET, PUT, DELETE `/api/departments/public/{publicId}` | Verify response/error parity; migrate frontend callers |
| User | BIGINT + `public_id` | `BaseEntity` | GET, PUT, enable, disable, DELETE `/api/users/public/{publicId}` | Verify response/error parity; migrate frontend callers |
| Attendance | BIGINT + `public_id` | Own immutable UUID field | GET `/api/attendance/public/{publicId}`; employee history by employee UUID; check-out by employee UUID | Confirm existing malformed/unknown UUID and route-parity coverage remains green |
| Leave request | BIGINT + `public_id` | `BaseEntity` | GET and approve/reject/cancel by UUID; employee history by employee UUID; self-service cancellation at `/api/me/leave/public/{publicId}/cancel` | Verify state-transition parity and confirm merged frontend callers use the UUID contract |
| Payroll | BIGINT + `public_id` | `BaseEntity` | GET, PUT, DELETE by UUID; employee history by employee UUID; `/api/payslips/public/{payrollPublicId}` and employee-owned `/api/me/payroll/public/{payrollPublicId}/payslip` | Frontend caller migration merged; verify deployed contract and retain employee-ownership checks on self-service downloads |
| Performance review | BIGINT + `public_id` | `BaseEntity` | GET, PUT, DELETE by UUID; employee history by employee UUID | Verify response/error parity and merged frontend caller coverage |
| Announcement | BIGINT + `public_id` | `BaseEntity` | GET, PUT and DELETE `/api/announcements/public/{publicId}` | Keep numeric compatibility routes; frontend caller migration merged |
| Notification | BIGINT + `public_id` | `BaseEntity` | Global and personal mark-read routes support public UUIDs; numeric routes remain compatible | Verify recipient-scope, invalid UUID and numeric/UUID behavior parity |
| System log | BIGINT + `public_id` | `BaseEntity` | Collection only | Confirm whether logs need externally addressable detail routes; otherwise keep identifiers out of public lookup surface |
| Company profile | Integer singleton key + `public_id` | `BaseEntity` | Singleton GET/PUT; no resource ID in route | UUID route is unnecessary for singleton operations; verify response exposure |
| Access bundle | BIGINT + `public_id` | UUID added/backfilled by Liquibase changeset `011` | GET/PUT/DELETE `/api/access/bundles/by-public-id/{publicId}`; response exposes UUID | Frontend bundle mutation callers migrated in PR #127; backend route/error-contract and deployed compatibility verification remain |
| Access role | BIGINT + `public_id` | UUID added/backfilled by Liquibase changeset `011` | GET/PUT/DELETE `/api/access/roles/by-public-id/{publicId}`; user-role assignment accepts `rolePublicIds` | Frontend role mutation and assignment callers migrated in PR #127; backend route/error-contract and deployed compatibility verification remain |
| Permission | Natural string primary key (`code`) | No UUID required | Read-only catalogue | Keep stable permission code as its public identifier |
| Compatibility role | Enum value | No UUID required | Used as a role value, not a CRUD resource | Keep enum code; it is not a database resource |
| Employee photo | Employee BIGINT key (one-to-one) | No independent UUID | Upload/read `/api/employees/public/{publicId}/photo` | Preserve numeric compatibility routes; photo identity remains the employee UUID |
| Access-role/bundle join rows | Composite relationship keys | No independent UUID | Managed through parent resources | Keep internal relationship keys private |

## Controller route audit

The controller audit covers the shared `com.ems.controller` package and domain controller packages including `employee`, `department`, `attendance`, `leave`, `payroll`, `performance`, `announcement`, `notification` and `report`. UUID route coverage exists for employee, department, user, attendance, leave, payroll (including staff and self-service payslip downloads), performance, announcements, employee photos, notifications, access bundles, access roles and user-role assignments. Numeric compatibility routes remain intentionally available.

Routes such as `/api/me/**`, dashboards, reports and collection endpoints are actor- or collection-scoped rather than resource-ID lookup routes. They do not need artificial UUID path segments.

## Migration and test follow-up

1. Keep the Liquibase UUID backfill additive: existing BIGINT keys and foreign keys must not change.
2. Verify legacy rows receive unique, non-null UUIDs, a database default and a unique constraint across all 13 UUID-bearing tables.
3. Keep the UUID route inventory synchronized with controller mappings, including self-service routes and file-download endpoints.
4. Maintain tests for generated UUID presence, uniqueness, immutability, repository lookup, malformed UUID (400), unknown UUID (404), and numeric/UUID authorization parity, including employee-owned self-service actions. The integration validation suite explicitly covers employee-photo lookup, staff payslip download, user-role assignment lookup and notification mark-read in addition to primary resource routes.
5. Verify fresh-database, legacy-schema and Flyway-to-Liquibase cutover behavior with PostgreSQL Testcontainers; never reset or recreate the client database.
6. Keep the OpenAPI contract synchronized and verify downstream clients against the deployed backend before release. Frontend caller migration PR #127 merged into frontend `Develop` on 24 December 2026 after required workflows passed. This completes the tracked frontend caller migration in source, but does not prove that the deployed backend `master` supports those calls. Gateway contract verification remains outstanding.

## Verification boundary

This inventory reflects controller mappings and entity inheritance on the audited `develop` revision. Frontend caller migration PR #127 is merged into frontend `Develop`; this inventory does not assert that the deployed backend `master` or gateway supports the full contract, or that production data has been independently verified. Remaining items must be completed and tested before issue #132 can be closed.
