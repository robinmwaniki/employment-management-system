# Public UUID resource routes and request references

**Contract scope:** backend `develop`. This document records implemented controller mappings on that branch; it does not claim that the deployed backend `master` branch or every downstream client has migrated.

Public UUIDs are stable resource identifiers, not credentials or authorization grants. Existing numeric routes and request fields remain available during the compatibility period.

## UUID routes

| Domain | Method | Route | Permission / behavior |
|---|---|---|---|
| Employee | GET | `/api/employees/public/{publicId}` | `employee.read` |
| Employee | PUT | `/api/employees/public/{publicId}` | `employee.update`; same validation and service operation as numeric route |
| Employee | DELETE | `/api/employees/public/{publicId}` | `employee.delete` |
| Employee photo | GET | `/api/employees/public/{publicId}/photo` | `employee.read`; photo identity is the employee UUID |
| Employee photo | POST | `/api/employees/public/{publicId}/photo` | `employee.update`; multipart upload |
| Department | GET / PUT / DELETE | `/api/departments/public/{publicId}` | Existing department read/update/delete permissions |
| User | GET | `/api/users/public/{publicId}` | `user.read` |
| User | PUT / DELETE | `/api/users/public/{publicId}` | `user.manage` |
| User | POST | `/api/users/public/{publicId}/enable`, `/disable` | `user.manage` |
| Attendance | GET | `/api/attendance/public/{publicId}` | Existing attendance read authorization |
| Attendance | GET | `/api/attendance/employee/public/{employeePublicId}` | `attendance.read`; paginated employee history |
| Leave | GET | `/api/leaves/public/{publicId}` | Existing leave read authorization |
| Leave | GET | `/api/leaves/employee/public/{employeePublicId}` | `leave.read`; paginated employee history |
| Leave | PUT | `/api/leaves/public/{publicId}/approve`, `/reject`, `/cancel` | Existing leave approval/rejection/cancellation authorization and state rules |
| Payroll | GET / PUT / DELETE | `/api/payroll/public/{publicId}` | Existing payroll read/update/delete authorization |
| Payroll | GET | `/api/payroll/employee/public/{employeePublicId}` | `payroll.read`; paginated employee history |
| Staff payslip | GET | `/api/payslips/public/{payrollPublicId}` | `payroll.read` |
| Self-service payslip | GET | `/api/me/payroll/public/{payrollPublicId}/payslip` | `payroll.self.read`; verifies ownership against the authenticated employee |
| Performance review | GET / PUT / DELETE | `/api/performance/public/{publicId}` | Existing performance read/update/delete authorization |
| Performance review | GET | `/api/performance/employee/public/{employeePublicId}` | `performance.read`; paginated employee history |
| Announcement | GET / PUT / DELETE | `/api/announcements/public/{publicId}` | `announcement.read` / `announcement.manage`; publication and expiry visibility rules remain enforced |
| Staff notification | POST | `/api/notifications/public/{publicId}/read` | `notification.manage` |
| Self-service notification | POST | `/api/me/notifications/public/{publicId}/read` | `notification.self.manage`; verifies the notification belongs to the authenticated employee |
| Self-service leave | POST | `/api/me/leave/public/{publicId}/cancel` | `leave.self.cancel`; verifies ownership and pending status |
| Access bundle | GET / PUT / DELETE | `/api/access/bundles/by-public-id/{publicId}` | `access.read` for GET; `access.manage` for mutations |
| Access role | GET / PUT / DELETE | `/api/access/roles/by-public-id/{publicId}` | `access.read` for GET; `access.manage` for mutations |
| User access assignments | GET / PUT | `/api/access/users/{userPublicId}/roles` | `access.read` for GET; `access.manage` for assignment; request supports `rolePublicIds` |

Collection routes such as `/api/employees`, `/api/notifications`, and self-service `/api/me/**` list routes remain collection- or actor-scoped and do not need artificial UUID path segments.

## Employee and access references in request payloads

Attendance, leave, payroll and performance request payloads accept either:

- `employeePublicId`: the stable public UUID; or
- `employeeId`: the legacy numeric identifier.

Exactly one employee identifier must be supplied. Supplying both or neither is rejected with a bad-request response.

Employee create/update accepts exactly one of `departmentPublicId` or legacy `departmentId`. User create/update accepts exactly one of `employeePublicId` or legacy `employeeId`.

Access-role create/update accepts `bundlePublicIds` as the stable references to access bundles. The compatibility `bundleIds` field remains supported. Custom-role assignment accepts `rolePublicIds`; compatibility `roleIds` remains supported. When both forms are supplied, the service resolves both sets and rejects missing or duplicate references.

Example leave request:

```json
{
  "employeePublicId": "6f5f6a1c-5d6a-4c25-9db0-6dbbfa9d2a2c",
  "leaveType": "ANNUAL",
  "startDate": "2026-12-20",
  "endDate": "2026-12-22",
  "reason": "Annual leave"
}
```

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

Example access-role request:

```json
{
  "code": "CUSTOM_STAFF",
  "name": "Custom staff",
  "description": "Read employee and leave data",
  "bundlePublicIds": [
    "6f5f6a1c-5d6a-4c25-9db0-6dbbfa9d2a2c"
  ]
}
```

Example custom-role assignment:

```json
{
  "rolePublicIds": [
    "6f5f6a1c-5d6a-4c25-9db0-6dbbfa9d2a2c"
  ]
}
```

Self-service routes derive the employee identity from the authenticated principal. They must not accept a client-supplied employee ID as proof of ownership.

## Compatibility and security

- Existing BIGINT primary keys and foreign keys remain internal persistence identifiers; this migration does not replace them.
- Existing numeric routes and request fields remain available during the compatibility period.
- UUID lookups use unique `public_id` columns and delegate to the same service operations as their numeric counterparts.
- Public UUIDs are identifiers only. Authorization, ownership, state transitions, audit logging and validation remain server-side.
- Malformed UUID path values are rejected as bad requests; unknown valid UUIDs use the resource-not-found response handler.
- Employee-scoped collection routes remain paginated and derive their actor from the authenticated principal where applicable.

## Deployment compatibility

The connected Render account deploys the frontend from `Develop` and the backend from `master`. Frontend caller migration [PR #127](https://github.com/robinmwaniki/ems_frontend/pull/127) merged into `Develop` on 24 December 2026 after required frontend checks passed. The backend `master` revision has not been verified to expose the complete UUID and permission contract documented here; its branch is behind `develop`. Because frontend `Develop` auto-deploys, verify the live frontend/backend contract before treating the migration as production-complete or promoting backend `develop`. Do not infer production compatibility from backend `develop` tests alone.

## Full resource inventory

See [API_PUBLIC_UUID_INVENTORY.md](API_PUBLIC_UUID_INVENTORY.md) for the entity audit, persistence identifiers, resources that still expose numeric identifiers, and remaining migration and test work.
