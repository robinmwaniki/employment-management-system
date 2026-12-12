# Authorization endpoint matrix

This document records the current backend authorization rollout on `develop`. It distinguishes controls already enforced from the remaining target policy. It does not claim that the authorization work in issue #151 is complete.

## Authorization invariants

- Backend Spring Security is the security boundary. Frontend navigation and button visibility are usability controls only.
- Permissions are loaded from the persisted user-to-role-to-bundle assignments. Never trust request payloads or the JWT `permissions` claim as grants.
- The JWT filter reloads current grants from the database for each authenticated request, so removed grants take effect on the next request rather than waiting for token expiry.
- Keep legacy `ROLE_*` authorities and the existing global role fallback until every protected endpoint has an explicit permission policy and allow/deny coverage.
- Employee self-service must derive the employee identity from the authenticated principal. A caller-supplied numeric ID or public UUID is not proof of ownership.
- Public UUIDs are resource identifiers, not authorization credentials.

## Current implementation status

| Domain / operation | Permission policy | Current status |
|---|---|---|
| Employee list, search, read | `employee.read` | Enforced on backend employee endpoints; see PR #185. |
| Employee create | `employee.create` | Enforced; see PR #185. |
| Employee update and photo upload | `employee.update` | Enforced; photo access retains controller authorization; see PR #185. |
| Employee delete | `employee.delete` | Enforced; see PR #185. |
| Department list/read | `department.read` | Enforced; employee read access is retained; see PR #189. |
| Department create/update/delete | `department.create`, `department.update`, `department.delete` | Enforced; see PR #189. |
| Staff performance read/create/update/delete | `performance.read`, `performance.create`, `performance.update`, `performance.delete` | Enforced; HR can read/create/update, while delete is reserved for a grant that includes `performance.delete`; see PR #190. |
| Employee performance self-service | Own-record policy | Separate `/api/me/performance` flow; verify principal-based ownership in any future changes. |
| Attendance | `attendance.read`, `attendance.manage` | Catalogue exists; complete endpoint-level permission migration and ownership-safe self-service remain outstanding. |
| Leave | `leave.read`, `leave.create`, `leave.approve`, `leave.manage` | Catalogue exists; complete endpoint-level permission migration and employee ownership-safe actions remain outstanding. |
| Payroll and payslips | `payroll.read`, `payroll.generate`, `payroll.manage` | Catalogue exists; complete endpoint-level permission migration and employee payslip ownership checks remain outstanding. |
| Reports and exports | `reports.read` | Catalogue exists; endpoint-level migration and data-scope tests remain outstanding. |
| User and access administration | `user.read`, `user.manage`, access-role/bundle permissions | Persistence and grant loading exist; administrator management APIs, self-elevation prevention, last-admin safeguards and audit events remain outstanding. |
| Notifications | `notification.read`, `notification.manage` | Catalogue exists; recipient-scoped reads and endpoint-level enforcement remain outstanding. Employee grants must not be added before recipient scoping is proven. |
| Announcements | `announcement.read`, `announcement.manage` | Catalogue exists; complete endpoint-level enforcement remains outstanding. |
| System/audit logs | `audit.read` | Catalogue exists; endpoint-level enforcement and immutable access-change audit events remain outstanding. |
| Company profile/settings | `settings.manage` | Catalogue exists; define a separate safe read policy if employee-facing screens need company details. |
| Dashboard aggregates | Domain-specific read grants | Inventory each data source; do not grant a broad dashboard permission to a payload that combines payroll, employee and attendance data. |
| Authentication and self-service | Authenticated principal plus domain-specific self-service rules | Preserve public login and ensure each `/api/me/**` operation derives ownership from the principal. |
| Demo-only endpoints | Demo-profile-only | Never include demo routes or synthetic data in production grants. |

## Permission catalogue and built-in bundles

The permission catalogue contains 40 codes, including employee, department, attendance, leave, payroll, reports, user/access, settings, performance, notification, announcement and audit permissions.

The seeded least-privilege bundles currently contain:
- Administrator: all 40 permissions.
- HR Manager: 21 permissions.
- Employee: 8 permissions.

Employee notification grants remain excluded until notification access is recipient-scoped. Existing enum roles and login compatibility are retained during the staged rollout.

## Remaining work for issue #151

1. Complete endpoint and sensitive-service enforcement for attendance, leave, payroll, reports, notifications, announcements, user/access administration, audit logs, settings and dashboard data.
2. Add administrator-only APIs for creating and maintaining custom roles/bundles and assigning them to users, with deny-by-default conflict semantics.
3. Prevent self-elevation, unsafe last-administrator removal and changes by disabled users.
4. Add immutable audit events for access-role, bundle and permission changes, recording actor, target, timestamp and before/after values.
5. Add permission-aware React navigation and action controls without treating the frontend as a security boundary.
6. Add allow/deny, revocation, ownership, migration and PostgreSQL Testcontainers coverage for every newly migrated domain.
7. Remove the broad role fallback only after the complete endpoint inventory has explicit policy and negative authorization tests.

## Required regression tests

- Authorized bundle can perform the operation; authenticated user without the grant receives 403; unauthenticated user receives 401.
- Employee cannot access another employee's record by changing a numeric ID or public UUID.
- Permission and bundle revocation deny the next request.
- Users cannot grant themselves permissions or alter their own access assignments.
- Existing built-in roles retain documented access through migration and login.
- Tests use isolated PostgreSQL Testcontainers data and never connect to production resources.
