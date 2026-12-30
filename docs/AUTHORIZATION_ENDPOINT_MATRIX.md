# Authorization endpoint matrix

This document records the backend authorization policy after the fine-grained controller enforcement and self-service permission migration. It distinguishes enforced controls from remaining acceptance work; issue #151 is not yet complete.

## Authorization invariants

- Backend Spring Security is the security boundary. Frontend navigation and button visibility are usability controls only.
- Permissions are loaded from persisted user-to-role-to-bundle assignments. Never trust request payloads or the JWT `permissions` claim as grants.
- The JWT filter reloads current grants from PostgreSQL for every authenticated request, so removed grants take effect on the next request rather than waiting for token expiry.
- Legacy `ROLE_*` authorities remain as compatibility claims for existing integrations. The main API filter chain admits explicit route groups for controller-level permission checks and denies every unmatched `/api/**` path; it no longer grants a broad administrator/HR-manager fallback.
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

Permission-protected API paths are admitted through the URL filter chain and then evaluated by Spring method security. The main API filter chain uses a deny-by-default rule for unmatched `/api/**` paths; there is no broad legacy administrator/HR-manager fallback. Keep new routes explicitly mapped and covered by method-level authorization.

## Permission catalogue and built-in bundles

The catalogue contains 45 permissions across employee, department, attendance, leave, payroll, reports, users/access, settings, performance, notifications, announcements and audit.

- Administrator: 45 permissions.
- HR Manager: 21 permissions.
- Employee: 14 least-privilege permissions, including read-only department catalogue access.

The employee bundle includes explicit permissions for read-only department lookup, profile/photo updates, own leave cancellation, own performance review reads, and recipient-scoped personal notifications. It does not grant the global notification API's `notification.read` or `notification.manage` authorities.

## Remaining work for issue #151

1. **Completed for the current inventory:** PostgreSQL bearer-token suites exercise the inventoried controller groups with granted, insufficient-permission and unauthenticated principals, including numeric/public-UUID aliases. Coverage includes access administration (PR #270), user numeric/public-UUID lifecycle (PR #275), employee CRUD/search, department CRUD, announcement CRUD, performance CRUD, reports/statutory exports/dashboard, settings/audit reads, and the existing leave/payroll/attendance/notification/self-service routes. Keep the matrix synchronized and add the same allow/forbid/unauthenticated cases whenever a new route or alias is introduced.
2. **Completed:** service safeguards reject disable/delete/demotion of the final enabled administrator using pessimistic row locking, return HTTP 409 Conflict, and PostgreSQL concurrency integration coverage verifies that concurrent requests cannot disable both remaining administrators.
3. **Completed for the access-control mutation lifecycle:** existing tests cover bundle create/update and audit-insert rollback; PR #251 covers custom-role creation/update and user-role assignment audit state; PR #268 covers role-assignment revocation before/after state; PR #273 covers bundle deletion and removed permissions; existing role-audit tests cover role lifecycle records. Audit rows retain actor, target/action, timestamp and the applicable before/after state.
4. **Implemented on frontend `Develop`:** permission-aware navigation and action controls are in place. Frontend PR `ems_frontend#137` additionally fixed the staff dashboard permission redirect loop, added a dedicated access-denied route with sign-out, and added navigation/guard regression tests. These controls remain presentation aids, never the security boundary.
5. **Completed:** PostgreSQL bearer-token tests cover same-token permission revocation, disabled-account rejection, self-elevation prevention (PR #252), and selected numeric/public-UUID ownership checks. Keep these regression tests in the required suite.
6. **Completed for the main API chain:** PR #278 replaces the broad `ADMIN`/`HR_MANAGER` fallback with `denyAll()` for unmatched `/api/**` routes. Explicit route groups proceed to controller method security; unknown paths are denied by default. The separate `demo` profile remains isolated and uses synthetic demo data.
7. Complete the cross-repository API contract and live frontend access-management workflow verification against an isolated staging environment. The connected Render frontend/backend services auto-deploy from production branches, preview deployments are disabled, and the EMS Neon project currently has only its `main` branch; do not use production as a test target.

## Required regression tests

- Authorized bundle can perform the operation; authenticated user without the grant receives 403; unauthenticated user receives 401.
- Employee cannot access another employee's record by changing a numeric ID or public UUID.
- Permission and bundle revocation deny the next request.
- Removing the final enabled administrator is rejected with HTTP 409 Conflict; account disable/delete/demotion paths are covered by service regression tests and database row locking.
- Users cannot grant themselves permissions or alter their own access assignments.
- Built-in role/bundle assignments survive fresh-database and legacy-schema migrations.
- Tests use isolated PostgreSQL Testcontainers data and never connect to production resources.


## Route-by-route controller inventory (develop)

The following inventory is transcribed from the application API controller mappings and method-security annotations on the current `develop` branch. The separate Spring Cloud Gateway `/gateway/fallback` internal circuit-breaker forward is not a public application API endpoint and is intentionally excluded. HTTP methods are shown explicitly so numeric compatibility aliases are not hidden behind a domain summary. `Authenticated` means the URL filter chain requires a valid bearer token and the method has no additional `@PreAuthorize` authority expression. Every other listed route is enforced by the stated method-level authority. This is an implementation inventory, not a claim that every route already has an individual positive/negative integration test.

| Controller | HTTP route | Required authority / access rule |
|---|---|---|
| Access administration | `GET /api/access/permissions` | `access.read` or `access.manage` |
| Access administration | `GET /api/access/bundles` | `access.read` or `access.manage` |
| Access administration | `POST /api/access/bundles` | `access.manage` |
| Access administration | `PUT /api/access/bundles/{id}` | `access.manage` |
| Access administration | `GET /api/access/bundles/by-public-id/{publicId}` | `access.read` or `access.manage` |
| Access administration | `PUT /api/access/bundles/by-public-id/{publicId}` | `access.manage` |
| Access administration | `DELETE /api/access/bundles/by-public-id/{publicId}` | `access.manage` |
| Access administration | `GET /api/access/roles` | `access.read` or `access.manage` |
| Access administration | `POST /api/access/roles` | `access.manage` |
| Access administration | `PUT /api/access/roles/{id}` | `access.manage` |
| Access administration | `GET /api/access/roles/by-public-id/{publicId}` | `access.read` or `access.manage` |
| Access administration | `PUT /api/access/roles/by-public-id/{publicId}` | `access.manage` |
| Access administration | `DELETE /api/access/roles/by-public-id/{publicId}` | `access.manage` |
| Access administration | `DELETE /api/access/bundles/{id}` | `access.manage` |
| Access administration | `DELETE /api/access/roles/{id}` | `access.manage` |
| Access administration | `GET /api/access/users/{userPublicId}/roles` | `access.read` or `access.manage` |
| Access administration | `PUT /api/access/users/{userPublicId}/roles` | `access.manage` |
| Announcements | `GET /api/announcements` | `announcement.read` |
| Announcements | `GET /api/announcements/public/{publicId}` | `announcement.read` |
| Announcements | `GET /api/announcements/{id}` | `announcement.read` |
| Announcements | `POST /api/announcements` | `announcement.manage` |
| Announcements | `PUT /api/announcements/{id}` | `announcement.manage` |
| Announcements | `PUT /api/announcements/public/{publicId}` | `announcement.manage` |
| Announcements | `DELETE /api/announcements/{id}` | `announcement.manage` |
| Announcements | `DELETE /api/announcements/public/{publicId}` | `announcement.manage` |
| Attendance | `POST /api/attendance/check-in` | `attendance.manage` |
| Attendance | `PUT /api/attendance/check-out/{employeeId}` | `attendance.manage` |
| Attendance | `PUT /api/attendance/check-out/public/{employeePublicId}` | `attendance.manage` |
| Attendance | `GET /api/attendance` | `attendance.read` |
| Attendance | `GET /api/attendance/{id}` | `attendance.read` |
| Attendance | `GET /api/attendance/employee/public/{employeePublicId}` | `attendance.read` |
| Attendance | `GET /api/attendance/public/{publicId}` | `attendance.read` |
| Authentication | `POST /api/auth/login` | Public |
| Authentication | `POST /api/auth/register` | `user.manage` |
| Authentication | `GET /api/auth/me` | Authenticated |
| Authentication | `POST /api/auth/change-password` | Authenticated; changes only the principal's password |
| Company profile | `GET /api/company-profile` | `settings.manage` |
| Company profile | `PUT /api/company-profile` | `settings.manage` |
| Dashboard | `GET /api/dashboard` | `reports.read` |
| Departments | `POST /api/departments` | `department.create` |
| Departments | `GET /api/departments` | `department.read` |
| Departments | `GET /api/departments/{id}` | `department.read` |
| Departments | `GET /api/departments/public/{publicId}` | `department.read` |
| Departments | `PUT /api/departments/{id}` | `department.update` |
| Departments | `PUT /api/departments/public/{publicId}` | `department.update` |
| Departments | `DELETE /api/departments/public/{publicId}` | `department.delete` |
| Departments | `DELETE /api/departments/{id}` | `department.delete` |
| Employees | `POST /api/employees` | `employee.create` |
| Employees | `GET /api/employees` | `employee.read` |
| Employees | `GET /api/employees/search` | `employee.read` |
| Employees | `GET /api/employees/{id}` | `employee.read` |
| Employees | `GET /api/employees/public/{publicId}` | `employee.read` |
| Employees | `PUT /api/employees/{id}` | `employee.update` |
| Employees | `PUT /api/employees/public/{publicId}` | `employee.update` |
| Employees | `DELETE /api/employees/{id}` | `employee.delete` |
| Employees | `DELETE /api/employees/public/{publicId}` | `employee.delete` |
| Employees | `POST /api/employees/{id}/photo` | `employee.update` |
| Employees | `GET /api/employees/{id}/photo` | `employee.read` |
| Employees | `POST /api/employees/public/{publicId}/photo` | `employee.update` |
| Employees | `GET /api/employees/public/{publicId}/photo` | `employee.read` |
| Leave | `POST /api/leaves` | `leave.create` |
| Leave | `GET /api/leaves` | `leave.read` |
| Leave | `GET /api/leaves/{id}` | `leave.read` |
| Leave | `PUT /api/leaves/{id}/approve` | `leave.approve` |
| Leave | `PUT /api/leaves/{id}/reject` | `leave.approve` |
| Leave | `PUT /api/leaves/{id}/cancel` | `leave.manage` |
| Leave | `GET /api/leaves/employee/public/{employeePublicId}` | `leave.read` |
| Leave | `GET /api/leaves/public/{publicId}` | `leave.read` |
| Leave | `PUT /api/leaves/public/{publicId}/approve` | `leave.approve` |
| Leave | `PUT /api/leaves/public/{publicId}/reject` | `leave.approve` |
| Leave | `PUT /api/leaves/public/{publicId}/cancel` | `leave.manage` |
| Self service | `GET /api/me/announcements` | `announcement.read` |
| Self service | `GET /api/me/performance` | `performance.self.read` |
| Self service | `GET /api/me/profile` | `employee.self.read` |
| Self service | `PUT /api/me/profile` | `employee.self.update` |
| Self service | `POST /api/me/photo` | `employee.self.update` |
| Self service | `GET /api/me/photo` | `employee.self.read` |
| Self service | `GET /api/me/leave` | `leave.self.read` |
| Self service | `POST /api/me/leave` | `leave.self.create` |
| Self service | `POST /api/me/leave/{id}/cancel` | `leave.self.cancel` |
| Self service | `POST /api/me/leave/public/{publicId}/cancel` | `leave.self.cancel` |
| Self service | `GET /api/me/attendance` | `attendance.self.read` |
| Self service | `POST /api/me/attendance/check-in` | `attendance.self.check-in` |
| Self service | `POST /api/me/attendance/check-out` | `attendance.self.check-out` |
| Self service | `GET /api/me/payroll` | `payroll.self.read` |
| Self service | `GET /api/me/payroll/public/{payrollPublicId}/payslip` | `payroll.self.read` |
| Self service | `GET /api/me/payroll/{payrollId}/payslip` | `payroll.self.read` |
| Self service | `GET /api/me/notifications` | `notification.self.read` |
| Self service | `GET /api/me/notifications/unread-count` | `notification.self.read` |
| Self service | `POST /api/me/notifications/public/{publicId}/read` | `notification.self.manage` |
| Self service | `POST /api/me/notifications/{id}/read` | `notification.self.manage` |
| Self service | `POST /api/me/notifications/read-all` | `notification.self.manage` |
| Notifications | `GET /api/notifications` | `notification.read` |
| Notifications | `POST /api/notifications/public/{publicId}/read` | `notification.manage` |
| Notifications | `POST /api/notifications/{id}/read` | `notification.manage` |
| Notifications | `POST /api/notifications/read-all` | `notification.manage` |
| Payroll | `POST /api/payroll` | `payroll.generate` |
| Payroll | `GET /api/payroll` | `payroll.read` |
| Payroll | `GET /api/payroll/{id}` | `payroll.read` |
| Payroll | `PUT /api/payroll/{id}` | `payroll.manage` |
| Payroll | `DELETE /api/payroll/{id}` | `payroll.manage` |
| Payroll | `GET /api/payroll/employee/{employeeId}` | `payroll.read` |
| Payroll | `GET /api/payroll/employee/public/{employeePublicId}` | `payroll.read` |
| Payroll | `GET /api/payroll/public/{publicId}` | `payroll.read` |
| Payroll | `PUT /api/payroll/public/{publicId}` | `payroll.manage` |
| Payroll | `DELETE /api/payroll/public/{publicId}` | `payroll.manage` |
| Payslips | `GET /api/payslips/{payrollId}` | `payroll.read` |
| Payslips | `GET /api/payslips/public/{payrollPublicId}` | `payroll.read` |
| Performance | `POST /api/performance` | `performance.create` |
| Performance | `GET /api/performance/{id}` | `performance.read` |
| Performance | `GET /api/performance` | `performance.read` |
| Performance | `GET /api/performance/employee/{employeeId}` | `performance.read` |
| Performance | `PUT /api/performance/{id}` | `performance.update` |
| Performance | `DELETE /api/performance/{id}` | `performance.delete` |
| Performance | `GET /api/performance/employee/public/{employeePublicId}` | `performance.read` |
| Performance | `GET /api/performance/public/{publicId}` | `performance.read` |
| Performance | `PUT /api/performance/public/{publicId}` | `performance.update` |
| Performance | `DELETE /api/performance/public/{publicId}` | `performance.delete` |
| Reports | `GET /api/reports/employees` | `reports.read` |
| Reports | `GET /api/reports/payroll` | `reports.read` |
| Reports | `GET /api/reports/leave` | `reports.read` |
| Reports | `GET /api/reports/attendance` | `reports.read` |
| Reports | `GET /api/reports/performance` | `reports.read` |
| Reports | `GET /api/reports/statutory-remittances` | `reports.read` |
| Reports | `GET /api/reports/statutory-remittances.csv` | `reports.read` |
| System logs | `GET /api/system-logs` | `audit.read` |
| Users | `GET /api/users` | `user.read` |
| Users | `POST /api/users` | `user.manage` |
| Users | `GET /api/users/public/{publicId}` | `user.read` |
| Users | `PUT /api/users/public/{publicId}` | `user.manage` |
| Users | `POST /api/users/public/{publicId}/enable` | `user.manage` |
| Users | `POST /api/users/public/{publicId}/disable` | `user.manage` |
| Users | `DELETE /api/users/public/{publicId}` | `user.manage` |
| Users | `PUT /api/users/{id}` | `user.manage` |
| Users | `POST /api/users/{id}/enable` | `user.manage` |
| Users | `POST /api/users/{id}/disable` | `user.manage` |
| Users | `DELETE /api/users/{id}` | `user.manage` |
| Demo profile only | `POST /api/demo/login` | Public only when the `demo` Spring profile is active; synthetic demo tokens only |

### Known test coverage versus inventory

Merged PostgreSQL bearer-token coverage now spans every controller group in this inventory: access administration; authentication and user lifecycle; employee CRUD/search/photo/profile; departments; announcements; attendance; leave; payroll and payslips; performance; reports, statutory exports and dashboard; notifications and self-service; company settings; and audit logs. Grouped integration suites exercise positive, forbidden and unauthenticated requests, including numeric and public-UUID aliases where both exist. Audit tests cover role/bundle lifecycle, before/after state, assignment/revocation and rollback on audit persistence failure. The matrix remains the maintenance inventory: retain ownership checks for ID-bearing routes and add equivalent coverage whenever routes change. Backend authorization implementation and its route-level PostgreSQL test coverage are complete on `develop`. The React permission-aware controls are implemented on frontend `Develop` (including PR #137). Issue #151 remains open for isolated cross-repository login, navigation, API allow/deny and revocation workflow verification; no live staging target is currently configured.
