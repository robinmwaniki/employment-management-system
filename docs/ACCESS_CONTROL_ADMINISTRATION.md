# EMS access-control administration

## Permission semantics

- Permissions are additive. A user's effective permission set is the union of permissions in every bundle attached to every assigned access role.
- There is no explicit deny or precedence override. Removing a permission from one bundle does not remove it if another assigned bundle still grants it.
- Every user retains the compatibility built-in role synchronized from the legacy role field. Custom roles are additive and cannot replace that built-in role.
- The reserved `ADMINISTRATOR_FULL_ACCESS` bundle is assigned only to the built-in administrator role. Built-in roles and bundles cannot be edited or deleted.
- A custom role may combine multiple bundles. A custom bundle may contain multiple domain permissions.

## API

All routes are under `/api/access`. Reads require `access.read` or `access.manage`; mutations require `access.manage`.

| Method | Route | Operation |
|---|---|---|
| GET | `/permissions` | Read the permission catalogue |
| GET | `/bundles` | List bundles |
| POST | `/bundles` | Create a custom bundle |
| PUT | `/bundles/{id}` | Update a custom bundle |
| DELETE | `/bundles/{id}` | Delete an unassigned custom bundle |
| GET | `/bundles/by-public-id/{publicId}` | Read a bundle by public UUID |
| PUT | `/bundles/by-public-id/{publicId}` | Update a custom bundle by public UUID |
| DELETE | `/bundles/by-public-id/{publicId}` | Delete an unassigned custom bundle by public UUID |
| GET | `/roles` | List roles |
| POST | `/roles` | Create a custom role |
| PUT | `/roles/{id}` | Update a custom role |
| DELETE | `/roles/{id}` | Delete an unassigned custom role |
| GET | `/roles/by-public-id/{publicId}` | Read a role by public UUID |
| PUT | `/roles/by-public-id/{publicId}` | Update a custom role by public UUID |
| DELETE | `/roles/by-public-id/{publicId}` | Delete an unassigned custom role by public UUID |
| GET | `/users/{userPublicId}/roles` | Read a user's role assignments |
| PUT | `/users/{userPublicId}/roles` | Replace a user's custom role assignments |

Numeric routes remain available for compatibility. New integrations should use public UUID routes and the `bundlePublicIds` / `rolePublicIds` request fields where supported.

The user assignment PUT body contains the complete set of custom role IDs or public UUIDs to assign. Built-in roles are preserved by the server. An empty set removes all custom role assignments.

## Administrative safeguards

- Target users are resolved by public UUID; roles and bundles are resolved by database IDs or public UUIDs returned by the API.
- An administrator cannot assign or change their own access roles.
- An administrator cannot edit a custom role or bundle currently assigned to their own account.
- Built-in roles/bundles cannot be edited or deleted.
- A bundle cannot be deleted while any role references it. A role cannot be deleted while any user is assigned to it.
- Unknown permission codes, bundles, roles and users are rejected; client-supplied role or permission strings are never trusted as grants.
- The full administrator bundle can only be assigned to the built-in administrator role.

## Revocation and audit

- The authentication layer reloads the user's persisted access graph when resolving authorities for requests; a stale JWT does not preserve a permission removed from the database.
- Disabled accounts remain unable to authenticate.
- Role, bundle and assignment create/update/delete operations write system-log audit entries using the acting principal from the security context. Update and assignment entries include before/after state; create/delete entries include the target and the associated permissions/bundles.
- Public UUIDs identify resources only and are never credentials or permission grants.
- Last-administrator protection and a fail-closed audit-write policy remain explicit release gates.

## Frontend

The System Users page contains the Roles & Bundles workspace. It reads current user assignments before replacing custom role assignments, preserves the built-in role, and excludes the signed-in administrator from the target-user selector. Client-side route and navigation checks are presentation aids only; backend method authorization is authoritative.
