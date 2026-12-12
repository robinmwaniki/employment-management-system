# Public UUID resource routes

Public UUIDs are stable resource identifiers, not credentials. Existing numeric routes remain available for compatibility while clients migrate.

## UUID routes added

| Domain | Method | Route | Permission / behavior |
|---|---|---|---|
| Attendance | GET | `/api/attendance/public/{publicId}` | Existing attendance read authorization |
| Leave | GET | `/api/leaves/public/{publicId}` | Existing leave read authorization |
| Leave | PUT | `/api/leaves/public/{publicId}/approve` | Existing approval authorization and pending-state rule |
| Leave | PUT | `/api/leaves/public/{publicId}/reject` | Existing rejection authorization and pending-state rule |
| Leave | PUT | `/api/leaves/public/{publicId}/cancel` | Existing staff cancellation authorization and status rule |
| Payroll | GET | `/api/payroll/public/{publicId}` | Existing payroll read authorization |
| Payroll | PUT | `/api/payroll/public/{publicId}` | Existing payroll update authorization |
| Payroll | DELETE | `/api/payroll/public/{publicId}` | Existing payroll delete authorization |
| Performance | GET | `/api/performance/public/{publicId}` | `performance.read` |
| Performance | PUT | `/api/performance/public/{publicId}` | `performance.update` |
| Performance | DELETE | `/api/performance/public/{publicId}` | `performance.delete` |

The UUID path parameter must be a valid UUID. Malformed UUID path values are rejected by Spring MVC as a bad request; unknown valid UUIDs use the existing resource-not-found response handler.

## Compatibility and security

- Existing numeric routes and internal BIGINT primary/foreign keys are unchanged.
- UUID lookups use the unique `public_id` database column.
- Mutating UUID routes delegate to the same service operations as the numeric routes, preserving validation, state transitions, notifications, logging and permission checks.
- Performance UUID routes carry the same explicit permission annotations as their numeric counterparts.
- Public UUIDs are identifiers only; they must never be treated as authentication tokens or authorization grants.

This route inventory covers attendance, leave, payroll and performance resource detail/mutation operations. Employee, department and user UUID routes are documented in the main API README. Employee-scoped list operations and request payload identifiers remain follow-up compatibility work.
