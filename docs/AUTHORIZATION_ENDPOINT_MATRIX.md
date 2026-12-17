# Authorization endpoint matrix

This document records the backend authorization policy after the fine-grained controller enforcement and self-service permission migration. It distinguishes enforced controls from remaining acceptance work; issue #151 is not yet complete.

## Authorization invariants

- Backend Spring Security is the security boundary. Frontend navigation and button visibility are usability controls only.
- Permissions are loaded from persisted user-to-role-to-bundle assignments. Never trust request payloads or the JWT `permissions` claim as grants.
- The JWT filter reloads current grants from PostgreSQL for every authenticated request, so removed grants take effect on the next request rather than waiting for token expiry.
- Legacy `ROLE_*` authorities remain for compatibility and for routes whose permission migration is not complete.
- Employee self-service derives employee identity from the authenticated principal. A caller-supplied numeric ID or public UUID is not proof of ownership.
- Public UUIDs are resource identifiers, not authorization credentials.

## Enforced domain policy

| Domain / operation | Required authority | Enforcement |
|---|---|---|
| Employee list, search, read | `employee.read` | Employee controller methods |
| Employee create/update/delete | `employee.create`, `employee.update`, `employee.delete` | Employee controller methods |
| Employee photo read/upload | `employee.read`, `employee.update` | Employee controller methods; self photo routes use self permissions |
| Employee profile read/update | `employee.self.read`, `employee.self.update` | `/api/me/profile` |
| Department list/read/create/update/delete | `department.read`, `department.create`, `department.update`, `department.delete` | Department controller methods |
| Staff attendance read/manage | `attendance.read`, `attendance.manage` | Attendance controller methods |
| Own attendance read/check-in/check-out | `attendance.self.read`, `attendance.self.check-in`, `attendance.self.check-out` | `/api/me/attendance/**` |
| Staff leave read/create/approve/manage | `leave.read`, `leave.create`, `leave.approve`, `leave.manage` | Leave controller methods |
| Own leave read/create/cancel | `leave.self.read`, `leave.self.create`, `leave.self.cancel` | `/api/me/leave/**` |
| Staff payroll read/generate/update/delete | `payroll.read`, `payroll.generate`, `payroll.manage` | Payroll controller methods |
| Own payroll and payslips | `payroll.self.read` | `/api/me/payroll/**`; service verifies ownership |
| Staff payslip download | `payroll.read` | `/api/payslips/{payrollId}` |
| Staff performance read/create/update/delete | `performance.read`, `performance.create`, `performance.update`, `performance.delete` | Performance controller methods |
| Own performance reviews | `performance.self.read` | `/api/me/performance`; employee ID comes from principal |
| Reports, statutory exports and dashboard aggregates | `reports.read` | Report and dashboard controller methods |
| User directory read and account administration | `user.read`, `user.manage` | User controller methods |
| User registration | `user.manage` | Auth controller method |
| Access catalogue/role/bundle reads | `access.read` or `access.manage` | Access administration controller |
| Access role/bundle/assignment mutations | `access.manage` | Access administration controller and service safeguards |
| Global notification reads and mutations | `notification.read`, `notification.manage` | Notification API controller |
| Own notification reads and mutations | `notification.self.read`, `notification.self.manage` | `/api/me/notifications/**`; recipient-scoped service methods |
| Announcement reads and mutations | `announcement.read`, `announcement.manage` | Announcement controller methods |
| System/audit log reads | `audit.read` | System-log controller |
| Company profile/settings | `settings.manage` | Company profile controller |
| Authentication identity/password change | Authenticated principal | `/api/auth/me` and `/api/auth/change-password`; only the current account is affected |

Permission-protected API paths are admitted through the URL filter chain and then evaluated by Spring method security. The broad legacy role fallback remains only for endpoints not yet migrated to an explicit domain permission.

## Permission catalogue and built-in bundles

The catalogue contains 45 permissions across employee, department, attendance, leave, payroll, reports, users/access, settings, performance, notifications, announcements and audit.

- Administrator: 45 permissions.
- HR Manager: 21 permissions.
- Employee: 14 least-privilege permissions, including read-only department catalogue access.

The employee bundle includes explicit permissions for read-only department lookup, profile/photo updates, own leave cancellation, own performance review reads, and recipient-scoped personal notifications. It does not grant the global notification API's `notification.read` or `notification.manage` authorities.

## Remaining work for issue #151

1. Complete the full route-by-route authorization inventory and add positive and negative tests for every controller method, including legacy numeric-ID aliases.
2. **Completed:** service safeguards reject disable/delete/demotion of the final enabled administrator using pessimistic row locking, return HTTP 409 Conflict, and PostgreSQL concurrency integration coverage verifies that concurrent requests cannot disable both remaining administrators.
3. Extend PostgreSQL integration coverage to verify durable audit rows for every access-role, bundle and user-assignment mutation, including authenticated actor, target, created timestamp and before/after state. Bundle creation/update audit persistence, before/after permission state, and rollback on audit-insert failure are covered; role and user-assignment mutation variants remain to be verified.
4. Complete permission-aware React navigation and action controls; these remain presentation aids, never the security boundary.
5. Verify access revocation, account disablement, self-elevation prevention and ownership behavior with bearer-token PostgreSQL integration tests.
6. Remove the broad legacy role fallback only after all remaining endpoints have explicit policy and allow/deny coverage.
7. Complete the cross-repository API contract and frontend access-management workflow verification.

## Required regression tests

- Authorized bundle can perform the operation; authenticated user without the grant receives 403; unauthenticated user receives 401.
- Employee cannot access another employee's record by changing a numeric ID or public UUID.
- Permission and bundle revocation deny the next request.
- Removing the final enabled administrator is rejected with HTTP 409 Conflict; account disable/delete/demotion paths are covered by service regression tests and database row locking.
- Users cannot grant themselves permissions or alter their own access assignments.
- Built-in role/bundle assignments survive fresh-database and legacy-schema migrations.
- Tests use isolated PostgreSQL Testcontainers data and never connect to production resources.
