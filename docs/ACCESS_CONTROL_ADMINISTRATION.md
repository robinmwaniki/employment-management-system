# EMS access-control administration

## Permission semantics

- Permissions are additive. A user's effective permission set is the union of permissions in every bundle attached to every assigned access role.
- There is no explicit deny or precedence override. Removing a permission from one bundle does not remove it if another assigned bundle still grants it.
- Every user retains the compatibility built-in role synchronized from the legacy role field. Custom roles are additive and cannot replace that built-in role.
- The reserved `ADMINISTRATOR_FULL_ACCESS` bundle is assigned only to the built-in administrator role. Built-in roles and bundles cannot be edited or deleted.
- A custom role may combine multiple bundles. A custom bundle may contain multiple domain permissions.

## API

All routes are under `/api/access`.

| Method | Route | Authority |
|---|---|---|
| GET | `/permissions` | `access.read` or `access.manage` |
| GET | `/bundles` | `access.read` or `access.manage` |
| POST | `/bundles` | `access.manage` |
| PUT | `/bundles/{id}` | `access.manage` |
| DELETE | `/bundles/{id}` | `access.manage` |
| GET | `/roles` | `access.read` or `access.manage` |
| POST | `/roles` | `access.manage` |
| PUT | `/roles/{id}` | `access.manage` |
| DELETE | `/roles/{id}` | `access.manage` |
| GET | `/users/{userPublicId}/roles` | `access.read` or `access.manage` |
| PUT | `/users/{userPublicId}/roles` | `access.manage` |

The user assignment PUT body contains the complete set of custom role IDs to assign. Built-in roles are preserved by the server. An empty set removes all custom role assignments.

## Administrative safeguards

- All target users are resolved by public UUID; roles and bundles are resolved by database IDs returned by the API.
- An administrator cannot assign or change their own access roles.
- An administrator cannot edit a custom role or bundle currently assigned to their own account.
- Built-in roles/bundles cannot be edited or deleted.
- A bundle cannot be deleted while any role references it. A role cannot be deleted while any user is assigned to it.
- Unknown permission codes, bundles, roles and users are rejected; client-supplied role or permission strings are never trusted as grants.
- Read operations allow `access.manage` as well as `access.read`, because a manager must be able to inspect the catalogue it manages.

## Revocation and audit

- The authentication layer reloads the user's persisted access graph when resolving authorities for requests; a stale JWT does not preserve a permission removed from the database.
- Disabled accounts remain unable to authenticate.
- Role, bundle and assignment create/update/delete operations write system-log audit entries with the acting principal, action, target and before/after values where applicable.
- Resource UUIDs identify resources only and are never credentials or permission grants.

## Frontend

The System Users page contains the Roles & Bundles workspace. It reads current user assignments before replacing custom role assignments, preserves the built-in role, and excludes the signed-in administrator from the target-user selector. Client-side route and navigation checks are presentation aids only; backend method authorization is authoritative.
