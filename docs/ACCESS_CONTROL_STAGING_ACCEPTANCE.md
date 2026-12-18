# Issue #151 — Access-control staging acceptance

**Status: test plan prepared; execution evidence not yet recorded.**

This plan validates the backend permission model and the separately maintained React client together. It is intended for an isolated staging deployment with synthetic accounts and records only. It is not evidence that staging has already passed and does not authorize a production deployment.

## Preconditions

- [ ] Backend, frontend and gateway commit SHAs are recorded and correspond to the candidate integration build.
- [ ] Backend and frontend are deployed to an isolated staging environment with HTTPS.
- [ ] The browser uses the gateway API origin; backend upstream access is restricted according to the selected hosting topology.
- [ ] PostgreSQL is a disposable staging database initialized by the current Liquibase changelog.
- [ ] Synthetic test accounts exist for Administrator, HR Manager, Employee, custom-role holder and a disabled account.
- [ ] Test identities have no real employee, payroll, contact, photo or biometric data.
- [ ] The operator can create/revoke access bundles and roles using the intended administrator workflow.
- [ ] No production tokens, secrets, database URLs or personal data are copied into the test record.

Record the environment name, deployment provider, source SHAs, image digests, database version, Liquibase state, test operator and run timestamp. Store secrets in the host secret manager or protected test-runner variables.

## Expected authorization semantics

- Effective permissions are the union of all permissions granted by the user's assigned roles and bundles.
- There is no explicit deny override. Removing a grant from one role does not revoke a permission still granted by another assigned role.
- The backend reloads persisted assignments for authenticated requests. Revocation and account disablement must take effect on the next request using the same otherwise-valid access token.
- Existing compatibility roles remain supported; custom permission holders must not be silently elevated to Administrator or HR Manager.
- Backend authorization is authoritative. Hiding a React control is not a security control.
- Employee self-service operations must resolve employee ownership from the authenticated principal, not from a client-supplied employee ID or UUID.
- Access-management mutations must be attributable to the authenticated actor and persisted audit records must include the target and relevant before/after state.

## Test identities and fixtures

Create the following synthetic identities and record only opaque test labels (never passwords or tokens):

| Label | Intended grants | Purpose |
|---|---|---|
| `stage-admin` | Built-in Administrator | Manage roles, bundles and assignments |
| `stage-hr-read` | Custom role with employee.read, leave.read and payroll.read | Verify least-privilege staff read access |
| `stage-leave-approver` | Custom role with leave.read and leave.approve | Verify domain-specific approval |
| `stage-employee-a` | Employee self-service permissions | Verify principal-bound ownership |
| `stage-employee-b` | Employee self-service permissions | Negative cross-employee ownership tests |
| `stage-custom-user` | A custom staff permission set without a built-in staff role | Verify custom-role frontend navigation |
| `stage-disabled` | Any role, then disabled during the run | Verify immediate account disablement |

Use uniquely prefixed synthetic employee, leave and payroll records. Do not use production-derived fixtures.

## Backend API acceptance

For each request, record method, route, test identity label, expected status, actual status, correlation ID and pass/fail. Never record the bearer token or response bodies containing sensitive data.

### Authentication and current identity

- [ ] Unauthenticated protected API request returns 401.
- [ ] Authenticated request to `GET /api/auth/me` returns the current account and server-derived permissions.
- [ ] A client-supplied or modified JWT permission claim cannot grant an authority absent from persisted assignments.
- [ ] Disabled account's previously issued token is rejected on its next request.

### Domain permission matrix

- [ ] `stage-hr-read` can read the employee directory when assigned `employee.read`.
- [ ] `stage-hr-read` cannot create, update or delete employees without the corresponding write/manage grants.
- [ ] `stage-leave-approver` can approve/reject the intended synthetic leave request.
- [ ] A user with `leave.read` but without `leave.approve` receives 403 for approval/rejection.
- [ ] A user with `payroll.self.read` cannot read the global payroll collection without `payroll.read`.
- [ ] An unauthenticated request receives 401 and an authenticated-but-underprivileged request receives 403.
- [ ] Numeric and public-UUID route aliases enforce the same permissions and ownership rules where both are supported.

### Assignment, union and revocation

- [ ] Administrator creates a custom bundle containing a known test permission.
- [ ] Administrator creates a custom role and attaches the bundle.
- [ ] Administrator assigns the role to `stage-custom-user`; `/api/auth/me` reflects the server-derived grant.
- [ ] Assign a second role that grants the same permission; removing the first role does not revoke the permission while the second grant remains.
- [ ] Remove the final grant while retaining the same unexpired access token; the next protected request is denied.
- [ ] Disabled user is rejected with the same previously issued token.
- [ ] A user cannot assign roles to themselves or modify/delete a role or bundle assigned to their own account.
- [ ] A custom administrator cannot mutate or delete protected built-in roles/bundles.
- [ ] Unknown, duplicate or invalid role/bundle references are rejected without partial mutation.

### Employee self-service ownership

- [ ] `stage-employee-a` can read/update only the self-service resources belonging to employee A.
- [ ] Attempts by employee A to read or mutate employee B's attendance, leave, payroll, photo or profile resources are denied.
- [ ] Supplying employee B's numeric ID or public UUID in a request cannot change the principal-bound target.
- [ ] Repeat applicable checks on numeric and UUID aliases.

### Audit persistence

- [ ] Create/update/delete access bundle actions create durable audit entries.
- [ ] Create/update/delete access role actions create durable audit entries.
- [ ] User role assignment and revocation create durable audit entries.
- [ ] Audit entries identify actor, target, timestamp and relevant before/after state without storing credentials or tokens.
- [ ] An induced audit persistence failure rolls back the associated access-management mutation.
- [ ] A user without access-management permission cannot read or mutate the access catalogue or audit records.

## React browser acceptance

Run in a clean browser session using the staging frontend URL. Record a screenshot or redacted browser test artifact for each result; screenshots must not contain tokens, personal data or secrets.

- [ ] Administrator can open account/access administration, list users, roles and bundles, and complete an authorized custom bundle/role workflow.
- [ ] Read-only staff user can view only permitted administration data; mutation controls are hidden or disabled.
- [ ] Custom-role holder with staff permissions can enter the staff workspace without being treated as `ROLE_ADMIN` or `ROLE_HR_MANAGER`.
- [ ] Navigation and page actions reflect the permission response from `/api/auth/me`.
- [ ] After a permission is revoked, the next protected API request is denied and the frontend refreshes current identity/permissions after a 403 rather than continuing to show stale access.
- [ ] Employee account sees only employee self-service navigation and data.
- [ ] Browser network inspection confirms API requests use the configured gateway origin and not a hard-coded backend origin.
- [ ] Browser checks confirm correct handling of 401, 403, CORS and expired/disabled accounts.

## Results record

Copy this table into the controlled staging run record. Do not mark a row passed without an observed result.

| Area | Result (PASS/FAIL/BLOCKED) | Evidence reference | Defect / PR |
|---|---|---|---|
| Authentication and current identity | NOT RUN | — | — |
| Domain permission matrix | NOT RUN | — | — |
| Assignment, union and revocation | NOT RUN | — | — |
| Employee self-service ownership | NOT RUN | — | — |
| Audit persistence | NOT RUN | — | — |
| React access administration | NOT RUN | — | — |
| Custom-role navigation and refresh | NOT RUN | — | — |
| Gateway/browser routing | NOT RUN | — | — |

## Completion criteria

Issue #151 can be closed only after the complete backend API and PostgreSQL integration coverage is green, all relevant frontend browser scenarios pass against a compatible isolated staging deployment, audit persistence is verified, defects are fixed and retested, and the evidence is reviewed by the release owner.

A green unit test, CI run, Docker build, screenshot of a hidden menu, or successful login alone is not sufficient. Do not run this plan against production. Do not promote `develop` to `master` or deploy production as part of this issue.
