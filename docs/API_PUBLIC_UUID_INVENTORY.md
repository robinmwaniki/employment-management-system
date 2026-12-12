# Public UUID endpoint and entity inventory

**Scope:** audit of the backend `develop` source after the UUID route and request-payload work. This is an implementation inventory, not a claim that every API client has migrated.

## Identifier policy

- Public UUIDs identify resources; they are never credentials, JWT claims, or permission grants.
- Keep existing BIGINT primary keys and foreign keys as internal persistence identifiers.
- Keep numeric routes and request fields during the compatibility period.
- For mutable resources, UUID and numeric routes must delegate to the same service operation so validation, ownership checks, authorization, state transitions, audit logging, and notifications remain identical.
- A UUID-backed entity does not have a complete public UUID API until its response contract, lookup route, mutation routes (where applicable), and invalid/unknown UUID behavior are covered.

## Resource inventory

| Resource / entity | Persistence identifier | Public UUID model | UUID route coverage on `develop` | Remaining work |
|---|---|---|---|---|
| Employee | BIGINT + `public_id` | `BaseEntity` | GET, PUT, DELETE `/api/employees/public/{publicId}`; list/search remain collection routes | Verify all response DTOs and invalid/unknown UUID tests; migrate frontend callers |
| Department | BIGINT + `public_id` | `BaseEntity` | GET, PUT, DELETE `/api/departments/public/{publicId}` | Verify response and error-contract tests; migrate frontend callers |
| User | BIGINT + `public_id` | `BaseEntity` | GET, PUT, enable, disable, DELETE `/api/users/public/{publicId}` | Verify response and error-contract tests; migrate frontend callers |
| Attendance | BIGINT + `public_id` | Own immutable UUID field | GET `/api/attendance/public/{publicId}`; employee history by employee UUID; check-out by employee UUID | Add UUID lookup/invalid UUID coverage and review check-in response contract |
| Leave request | BIGINT + `public_id` | `BaseEntity` | GET and approve/reject/cancel by UUID; employee history by employee UUID | Verify every state-transition UUID path has parity tests with numeric routes |
| Payroll | BIGINT + `public_id` | `BaseEntity` | GET, PUT, DELETE by UUID; employee history by employee UUID | Review payslip/PDF resource lookup and add UUID support where a payroll ID is accepted |
| Performance review | BIGINT + `public_id` | `BaseEntity` | GET, PUT, DELETE by UUID; employee history by employee UUID | Verify response/error parity and frontend caller migration |
| Announcement | BIGINT + `public_id` | `BaseEntity` | No UUID resource route; controller uses numeric `/{id}` routes | Add UUID lookup/update/delete routes and response/request contract tests if announcements remain externally addressable |
| Notification | BIGINT + `public_id` | `BaseEntity` | Collection and mark-read routes are user-scoped but mark-read currently uses numeric `/{id}` | Add UUID mark-read route or switch response/client contract with numeric compatibility |
| System log | BIGINT + `public_id` | `BaseEntity` | Collection only | Confirm whether logs need externally addressable detail routes; otherwise keep identifiers out of public lookup surface |
| Company profile | Integer singleton key + `public_id` | `BaseEntity` | Singleton GET/PUT; no resource ID in route | UUID route is unnecessary for singleton operations; verify whether response should expose UUID |
| Access bundle | BIGINT | No UUID field | Collection plus numeric update/delete `/{id}` | Add immutable UUID, safe backfill/constraints, UUID update/delete routes, and UUID references in role assignment requests |
| Access role | BIGINT | No UUID field | Collection plus numeric update/delete `/{id}`; user-role lookup uses user UUID | Add immutable UUID, safe backfill/constraints, UUID update/delete routes, and UUID references in assignment requests |
| Permission | Natural string primary key (`code`) | No UUID required | Read-only catalogue | Keep stable permission code as its public identifier |
| Compatibility role | Enum value | No UUID required | Used as a role value, not a CRUD resource | Keep enum code; it is not a database resource |
| Employee photo | Employee BIGINT key (one-to-one) | No independent UUID | Accessed through employee-scoped photo routes | Use the employee public UUID for new photo routes; preserve employee numeric compatibility |
| Access-role/bundle join rows | Composite relationship keys | No independent UUID | Managed through parent resources | Keep internal relationship keys private |

## Controller route audit

The controller audit covered the current API controllers under `com.ems.controller`, `com.ems.employee.controller`, and `com.ems.department.controller`. It identified UUID route coverage for employee, department, user, attendance, leave, payroll, and performance resources. Access bundles/roles, announcements, and notification mark-read remain the clearest externally visible numeric-ID gaps.

Routes such as `/api/me/**`, dashboards, reports, and collection endpoints are actor- or collection-scoped rather than resource-ID lookup routes. They do not need artificial UUID path segments.

## Migration and test follow-up

1. Extend the UUID migration only for externally addressable resources that still lack a UUID (currently access bundles and access roles; announcement/notification already inherit `BaseEntity`).
2. Add UUID route and request-reference parity for announcements, notifications, and access administration while retaining numeric compatibility.
3. Add tests for generated UUID presence, uniqueness, immutability, repository lookup, malformed UUID (400), unknown UUID (404), and numeric/UUID authorization parity.
4. Verify the existing-row Liquibase backfill with PostgreSQL Testcontainers; never reset or recreate the client database.
5. Publish the complete OpenAPI contract and migrate gateway/frontend callers only after the downstream contract is verified.

## Verification boundary

This inventory reflects controller mappings and entity inheritance on the audited `develop` revision. It does not assert that frontend callers, gateway contracts, or production data have migrated. The remaining items must be completed and tested before issue #132 can be closed.
