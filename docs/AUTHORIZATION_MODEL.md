# EMS authorization model

## Compatibility and rollout

The existing `users.role` enum is retained as a compatibility field. Existing logins and role-based route rules continue to work while the permission migration is completed incrementally. Liquibase creates built-in access roles and assigns existing users to the matching role using the existing `users.role` value. It does not rewrite users, passwords, or legacy role values.

The backend loads the user's current role-to-bundle-to-permission assignments from PostgreSQL when authenticating each request. The signed JWT keeps the existing `roles` claim for gateway compatibility and includes a separate `permissions` claim for clients that need to render permission-aware controls. The backend never accepts client-supplied role or permission claims as grants.

## Permission naming

Permissions use the stable `domain.action` convention. Self-service permissions are explicit, for example `leave.self.read`, `leave.self.cancel`, `attendance.self.check-in`, and `notification.self.read`; they are not inferred from a generic read permission.

The 45-code catalogue covers employees, departments, attendance, leave, payroll, reports, users, access administration, settings, performance, notifications, announcements, and audit. New permission codes are introduced through reviewed Liquibase changesets rather than accepted as arbitrary client strings.

## Access bundles and roles

- A permission describes one backend capability.
- An access bundle groups permissions for a reusable responsibility.
- An access role groups one or more bundles.
- A user can hold multiple access roles; effective permissions are the union of the permissions in all assigned bundles.
- The built-in Administrator role receives all 45 permissions.
- The built-in HR Manager role receives the 21-permission HR operations bundle.
- The built-in Employee role receives 14 least-privilege permissions, including read-only department lookup and recipient-scoped personal notifications.

There is no implicit deny override in this phase: effective permissions are additive. A later policy extension must define explicit deny precedence before deny rules are introduced. Built-in roles and bundles are protected templates; custom roles and bundles are managed through the access administration API.

## Security boundary

Permission authorities are loaded from the database, not from request payloads or untrusted JWT content. The JWT filter reloads the user and current assignments for each authenticated request, so revoking an assignment takes effect on the next request. Disabling a user also rejects their existing token immediately.

Permission-protected controller methods use explicit `@PreAuthorize` authorities. URL-level rules allow those authenticated requests to reach method security rather than prematurely rejecting a custom role based only on its compatibility enum. Routes not yet migrated retain the legacy role fallback until their endpoint policy and regression tests are complete.

Employee self-service methods have operation-specific authorities and continue to derive employee identity from the authenticated principal. Numeric IDs and public UUIDs are identifiers only; service-level ownership checks remain mandatory.

## Audit and administration

Access role, bundle and user-assignment mutations write system-log audit entries using the authenticated actor from the security context. Create/update/delete operations include the target and the relevant before/after permission, bundle or role state. These security audit writes use a strict persistence path inside the access-administration transaction: if the audit insert fails, the access mutation fails and rolls back. General application logs retain their non-blocking behavior. The access service prevents self-assignment, self-modification of assigned roles/bundles, mutation of built-in roles/bundles, and deletion while resources remain assigned.

The remaining authorization acceptance work includes a complete route-by-route allow/deny matrix, durable audit-row coverage for every role/bundle/user-assignment mutation, permission-aware React workflows, and verification of revocation, disabled-account and ownership behavior with bearer-token PostgreSQL integration tests. Last-administrator safeguards (including concurrent requests), strict audit-failure rollback, and bundle permission before/after audit persistence now have regression coverage. Do not treat the current rollout as complete until the remaining gates pass.

## Public identifiers for access resources

Access bundles and access roles retain their internal BIGINT primary keys and join-table foreign keys. Each resource also has an immutable, unique UUID `publicId`, backfilled by Liquibase changeset `011-access-control-public-uuids`. New records receive a UUID from the entity lifecycle callback and PostgreSQL column default.

Access bundle and role response objects expose `publicId`. Numeric update/delete routes and numeric request fields remain temporarily available for compatibility. New integrations should use UUID routes:

- `GET /api/access/bundles/by-public-id/{publicId}`
- `PUT /api/access/bundles/by-public-id/{publicId}`
- `DELETE /api/access/bundles/by-public-id/{publicId}`
- `GET /api/access/roles/by-public-id/{publicId}`
- `PUT /api/access/roles/by-public-id/{publicId}`
- `DELETE /api/access/roles/by-public-id/{publicId}`

Role creation/update requests may reference bundles using `bundlePublicIds`; user role assignment requests may use `rolePublicIds`. Numeric fields are retained during the compatibility phase. UUIDs are identifiers, not authentication credentials or authorization grants.
