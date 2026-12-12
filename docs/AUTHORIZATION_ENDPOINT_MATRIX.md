# Authorization endpoint matrix

This document is the implementation inventory for issue #151. It describes the current REST surface on `develop` and the intended permission boundary. It is not a claim that all listed permissions are already enforced. Until each endpoint is migrated, the existing Spring Security role rules remain the fallback.

## Enforcement rules

- Enforce authorization on the backend with Spring Method Security; React visibility is usability only.
- Use exact permission authorities from the persisted access-role/bundle graph. Do not authorize from the JWT `permissions` claim or request payload.
- Use domain permissions at controller/service boundaries. Sensitive service methods must also be protected when they can be called outside the controller.
- Preserve the existing `ROLE_*` authorities during the staged rollout. Do not loosen the global `/api/**` role fallback until every endpoint has an explicit policy and an allow/deny test.
- Employee self-service must resolve the employee from the authenticated principal. Never accept a caller-supplied employee ID as proof of ownership.
- Revocation must take effect on the next authenticated request because the JWT filter reloads current user grants from the database.

## Current endpoint inventory and target permissions

| API surface | Operations | Target permission | Notes |
|---|---|---|---|
| `/api/employees` | list, search, get | `employee.read` | HR/admin only; photo retrieval is also employee data. |
| `/api/employees` | create | `employee.create` | HR/admin. |
| `/api/employees/{id}` | update, photo upload | `employee.update` | HR/admin; validate employee and file ownership at service boundary. |
| `/api/employees/{id}` | delete | `employee.delete` | Administrator-only by default; consider explicit elevated grant for HR. |
| `/api/departments` | list, get | `department.read` | Current controller also permits employees; preserve that behavior only if the employee role is deliberately granted this permission or the route is redesigned as self-service-safe. |
| `/api/departments` | create | `department.create` | HR/admin. |
| `/api/departments/{id}` | update | `department.update` | HR/admin. |
| `/api/departments/{id}` | delete | `department.delete` | Administrator-only by default. |
| `/api/attendance` | list, get | `attendance.read` | HR/admin; employee access must use own-record endpoint and ownership lookup. |
| `/api/attendance/check-in`, `/check-out/{employeeId}` | check-in/out | `attendance.manage` for administrative operation | Current API accepts no authenticated employee binding on check-in and takes an employee ID on check-out. Do not grant self-service permissions until ownership is derived from the principal and routes are safe. |
| `/api/leaves` | list, get | `leave.read` | HR/admin. Employee own requests must use self-service endpoints. |
| `/api/leaves` | apply | `leave.self.create` after deriving employee from principal; otherwise `leave.create` only for trusted administrative creation | Current request contract must be reviewed before granting employee access. |
| `/api/leaves/{id}/approve`, `/reject` | approve/reject | `leave.approve` | HR/admin. |
| `/api/leaves/{id}/cancel` | cancel | `leave.manage` for HR; employee cancellation needs an ownership-aware self-service operation. |
| `/api/payroll` | list, get | `payroll.read` | HR/admin; employee payslip access must be ownership-scoped. |
| `/api/payroll` | generate | `payroll.generate` | HR/admin. |
| `/api/payroll/{id}` | update, delete | `payroll.manage` | Administrator/elevated payroll operator; not included in the default HR bundle. |
| `/api/payroll/employee/{employeeId}` | employee payroll history | `payroll.read` for HR; self-service must not trust the path ID | Replace or supplement with authenticated own-record route. |
| `/api/payslips/{payrollId}` | PDF download | `payroll.read` for HR; employee requires payroll-to-employee ownership verification | Current ID-based route must not be exposed to employee self-service without ownership enforcement. |
| `/api/reports/**` | report reads and exports | `reports.read` | Includes statutory remittance CSV; sensitive payroll data. |
| `/api/users` | list | `user.read` | Administrator-only by default. |
| `/api/users` | create, update, enable, disable, delete | `user.manage` | Must prevent self-elevation and unsafe last-admin removal. |
| `/api/company-profile` | read/update | `settings.manage` | Consider a separate non-sensitive company-profile read permission if needed by employee-facing UI. |
| `/api/system-logs` | read | `user.manage` pending a dedicated audit/log permission | Never expose logs to ordinary HR or employees by default. |
| `/api/notifications` | list, mark read | New `notification.read` / `notification.manage` permissions required | Current controller is HR/admin-only; user-specific notifications need recipient scoping. |
| `/api/announcements` | list/get | New `announcement.read` permission or authenticated-public policy | Current controller documents signed-in read access. |
| `/api/announcements` | create/update/delete | New `announcement.manage` permission required | Current controller allows HR/admin. |
| `/api/performance` | read/create/update/delete | New `performance.read`, `performance.create`, `performance.update`, `performance.delete` permissions required | Employee access must be limited to own reviews where supported. |
| `/api/auth/**`, `/api/me/**` | login, current user, password, profile and self-service workflows | Public login; `employee.self.read` and domain-specific `*.self.*` grants | Inventory each `MeController` mapping and verify ownership from principal before changing its current authenticated-only policy. |
| `/api/dashboard/**` | dashboard data | Domain-specific read permissions for each data source | Avoid a single broad dashboard permission if payload combines payroll, employee and attendance data. |
| `/api/demo/**` | synthetic demo operations | Demo-profile-only policy | Never include demo routes in production authorization grants. |

## Permission catalogue gaps

The current seeded catalogue covers employee, department, attendance, leave, payroll, reports, user, access and settings. The endpoint inventory identifies missing permissions for:

- performance
- notifications
- announcements
- audit/system-log reads
- potentially dashboard aggregates and company-profile reads

Add these codes through a forward-only Liquibase changeset before applying annotations that reference them. Do not edit an already-applied changeset.

## Recommended rollout sequence

1. Add the missing permission codes and define least-privilege bundle membership.
2. Add domain-oriented permission constants/annotations and method-security tests.
3. Migrate HR/admin endpoints in focused domain PRs, starting with employee and department read/write operations.
4. Implement ownership-aware employee self-service operations for attendance, leave, payroll/payslips and performance before granting any `*.self.*` authority to ID-based routes.
5. Migrate user/access administration and audit logging, including immutable before/after audit events.
6. Migrate remaining controllers, then remove the broad role fallback only after endpoint coverage and negative authorization tests prove deny-by-default behavior.

## Required tests per migrated endpoint

- Allowed role/bundle can perform the operation.
- Authenticated user without the permission receives 403.
- Unauthenticated user receives 401.
- Employee cannot access another employee's resource by changing a path/query ID.
- Removing a bundle/permission denies the next request without relying on token expiry.
- Existing built-in roles retain only their documented access.
- Tests use isolated PostgreSQL Testcontainers data and never contact production resources.
