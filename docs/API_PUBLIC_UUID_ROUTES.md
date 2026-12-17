# Public UUID resource routes and request references

Public UUIDs are stable resource identifiers, not credentials. Existing numeric routes and request fields remain available for compatibility while clients migrate.

## UUID routes

| Domain | Method | Route | Permission / behavior |
|---|---|---|---|
| Employee | GET | `/api/employees/public/{publicId}` | `employee.read` |
| Employee | PUT / DELETE | `/api/employees/public/{publicId}` | Existing update/delete permissions and service validation |
| Employee photo | GET / POST | `/api/employees/public/{publicId}/photo` | Employee read/update permissions |
| Department | GET / PUT / DELETE | `/api/departments/public/{publicId}` | Existing department permissions |
| User | GET / PUT / DELETE | `/api/users/public/{publicId}` | Existing user read/manage permissions |
| User | POST | `/api/users/public/{publicId}/enable`, `/disable` | `user.manage` |
| Announcement | GET / PUT / DELETE | `/api/announcements/public/{publicId}` | Read/manage permissions; employee visibility dates remain enforced |
| Payslip | GET | `/api/payslips/public/{payrollPublicId}` | `payroll.read`; staff payslip download |
| Self-service payslip | GET | `/api/me/payroll/public/{payrollPublicId}/payslip` | `payroll.self.read`; verifies ownership against authenticated employee |
| Self-service leave | POST | `/api/me/leave/public/{publicId}/cancel` | `leave.self.cancel`; verifies ownership and pending status |


| Domain | Method | Route | Permission / behavior |
|---|---|---|---|
| Attendance | GET | `/api/attendance/public/{publicId}` | Existing attendance read authorization |
| Attendance | GET | `/api/attendance/employee/public/{employeePublicId}` | `attendance.read`; paginated employee attendance |
| Leave | GET | `/api/leaves/public/{publicId}` | Existing leave read authorization |
| Leave | GET | `/api/leaves/employee/public/{employeePublicId}` | `leave.read`; paginated employee leave history |
| Leave | PUT | `/api/leaves/public/{publicId}/approve` | Existing approval authorization and pending-state rule |
| Leave | PUT | `/api/leaves/public/{publicId}/reject` | Existing rejection authorization and pending-state rule |
| Leave | PUT | `/api/leaves/public/{publicId}/cancel` | Existing staff cancellation authorization and status rule |
| Payroll | GET | `/api/payroll/public/{publicId}` | Existing payroll read authorization |
| Payroll | GET | `/api/payroll/employee/public/{employeePublicId}` | `payroll.read`; paginated employee payroll history |
| Payroll | PUT | `/api/payroll/public/{publicId}` | Existing payroll update authorization |
| Payroll | DELETE | `/api/payroll/public/{publicId}` | Existing payroll delete authorization |
| Performance | GET | `/api/performance/public/{publicId}` | `performance.read` |
| Performance | GET | `/api/performance/employee/public/{employeePublicId}` | `performance.read`; paginated employee reviews |
| Performance | PUT | `/api/performance/public/{publicId}` | `performance.update` |
| Performance | DELETE | `/api/performance/public/{publicId}` | `performance.delete` |

Malformed UUID path values are rejected by Spring MVC as a bad request; unknown valid UUIDs use the existing resource-not-found response handler. Self-service UUID operations derive the employee identity from the authenticated principal and do not accept a client-supplied employee ID.

## Employee references in request payloads

Attendance, leave, payroll and performance request payloads accept either:

- `employeePublicId`: the stable public UUID; or
- `employeeId`: the legacy numeric identifier.

Exactly one identifier must be supplied. Supplying both or neither is rejected with a bad-request response. Numeric request payloads remain compatible with existing clients.

Example:

```json
{
  "employeePublicId": "6f5f6a1c-5d6a-4c25-9db0-6dbbfa9d2a2c",
  "leaveType": "ANNUAL",
  "startDate": "2026-12-20",
  "endDate": "2026-12-22",
  "reason": "Annual leave"
}
```

Employee and user administration requests also support stable references:

- Employee create/update accepts exactly one of `departmentPublicId` or legacy `departmentId`.
- User create/update accepts exactly one of `employeePublicId` or legacy `employeeId`.
- Performance review updates resolve the employee using the same exclusive `employeePublicId` / `employeeId` contract as creation.
- Existing numeric request fields remain supported; sending both identifiers or neither is rejected rather than silently preferring one.

Example employee request:

```json
{
  "firstName": "Amina",
  "lastName": "Otieno",
  "email": "amina@example.test",
  "phoneNumber": "+254700000000",
  "salary": 75000,
  "hireDate": "2026-01-05",
  "departmentPublicId": "6f5f6a1c-5d6a-4c25-9db0-6dbbfa9d2a2c"
}
```

Example user request:

```json
{
  "employeePublicId": "6f5f6a1c-5d6a-4c25-9db0-6dbbfa9d2a2c",
  "username": "amina.otieno",
  "password": "use-a-strong-secret",
  "role": "ROLE_EMPLOYEE"
}
```

The leave workflow uses a pessimistic employee-row lock for both numeric and UUID lookups, preserving the existing concurrent date-overlap protection.

## Compatibility and security

- Existing numeric routes, request fields and internal BIGINT primary/foreign keys are unchanged.
- UUID lookups use the unique `public_id` database column.
- Mutating UUID routes delegate to the same service operations as numeric routes, preserving validation, state transitions, notifications, logging and permission checks.
- Public UUIDs are identifiers only; they must never be treated as authentication tokens or authorization grants.
- Employee-scoped list routes use the employee's public UUID and are paginated with `page` and `size` query parameters (defaults: 0 and 10).
- Complete gateway/frontend caller migration remains follow-up work.

Employee, department and user UUID routes are documented in the main API README.

## Full resource inventory

See [API_PUBLIC_UUID_INVENTORY.md](API_PUBLIC_UUID_INVENTORY.md) for the controller/entity audit, resources that still expose numeric identifiers, and the remaining migration and test work.
