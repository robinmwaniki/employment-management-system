# EMS authorization model

## Compatibility and rollout

The existing `users.role` enum is retained as a compatibility field. Existing logins and role-based route rules continue to work while permission enforcement is introduced incrementally. The Liquibase migration creates built-in access roles and assigns every existing user to the matching role using the existing `users.role` value. It does not rewrite users, passwords, or legacy role values.

The backend loads the user's current role-to-bundle-to-permission assignments from PostgreSQL when authenticating each request. The signed JWT keeps the existing `roles` claim for gateway compatibility and includes a separate `permissions` claim for clients that need to render permission-aware controls. The backend never accepts client-supplied role or permission claims as grants.

## Permission naming

Permissions use the stable `domain.action` convention. Self-service permissions are explicit, for example `leave.self.read` and `attendance.self.check-in`; they are not inferred from a generic read permission.

The initial catalogue covers employees, departments, attendance, leave, payroll, reports, users, access administration, and settings. Add new permission codes through reviewed migrations rather than accepting arbitrary strings from clients.

## Access bundles and roles

- A permission describes one backend capability.
- An access bundle groups permissions for a reusable responsibility.
- An access role groups one or more bundles.
- A user can hold multiple access roles; effective permissions are the union of the permissions in all assigned bundles.
- The built-in Administrator role receives the complete current catalogue.
- The built-in HR Manager role receives the HR operations bundle.
- The built-in Employee role receives only self-service permissions.

There is no implicit deny override in this first phase: effective permissions are additive. A later policy extension must define explicit deny precedence before deny rules are introduced. Built-in roles and bundles are protected templates; custom roles and bundles are managed through the access administration API.

## Security boundary

Permission authorities are loaded from the database, not from request payloads or unverified JWT content. Revoking an assignment takes effect on the next authenticated request because the JWT filter reloads the user and current assignments for every request. Disabling a user continues to reject their existing token immediately.

This foundation does not yet replace the existing route-level role checks. The next authorization changes must add domain-specific permission checks at controller/service boundaries and cover allow/deny behavior with tests. React navigation and button visibility are usability features only; backend authorization remains authoritative.

## Audit and administration

Access role, bundle, and assignment mutation endpoints must be administrator-only and must write an audit record with actor, target, timestamp, and before/after state. Do not expose mutation endpoints until those audit guarantees and authorization checks are implemented.


## Public identifiers for access resources

Access bundles and access roles retain their internal BIGINT primary keys and join-table foreign keys. Each resource also has an immutable, unique UUID `publicId`, backfilled by Liquibase changeset `011-access-control-public-uuids`. New records receive a UUID from the entity lifecycle callback and the PostgreSQL column default.

Access bundle and role response objects expose `publicId`. Existing numeric update/delete routes and numeric request fields remain temporarily available for compatibility. New integrations should use UUIDs:

- `GET /api/access/bundles/by-public-id/{publicId}`
- `PUT /api/access/bundles/by-public-id/{publicId}`
- `DELETE /api/access/bundles/by-public-id/{publicId}`
- `GET /api/access/roles/by-public-id/{publicId}`
- `PUT /api/access/roles/by-public-id/{publicId}`
- `DELETE /api/access/roles/by-public-id/{publicId}`

Role creation/update requests may reference bundles using `bundlePublicIds`; user role assignment requests may use `rolePublicIds`. Numeric fields are retained during the compatibility phase. UUIDs are identifiers, not authentication credentials or authorization grants.
