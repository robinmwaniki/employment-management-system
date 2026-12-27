# EMS Domain-Oriented Package Architecture

## Purpose

EMS is a modular monolith. Organize code around business capabilities rather than technical layers so a domain's HTTP API, application rules, persistence, and tests can be understood together. This is an incremental refactor: preserve existing REST routes, JSON payloads, authorization, Liquibase history, database mappings, and runtime behavior.

## Inventory tracking

The repository's domain-by-domain package snapshots and their merge status are tracked in [DOMAIN_MIGRATION_INVENTORY_INDEX.md](DOMAIN_MIGRATION_INVENTORY_INDEX.md). Those inventories are planning aids, not proof of complete reference audits or end-to-end migrations. Issue #133 remains open until the agreed migrations and architecture guardrails are completed.

## Target production package map

Root package: `com.ems`.

```text
com.ems
├── EmployeeManagementSystemApplication
├── employee/
│   ├── controller/
│   ├── dto/
│   ├── entity/
│   ├── mapper/
│   ├── repository/
│   └── service/
├── department/
│   ├── controller/
│   ├── dto/
│   ├── entity/
│   ├── mapper/
│   ├── repository/
│   └── service/
├── attendance/
├── leave/
├── payroll/
├── performance/
├── notification/
├── announcement/
├── identity/                 # users, authentication, roles and account lifecycle
├── company/                  # company profile and organization settings
├── reporting/                # dashboards, reports, PDF and statutory remittance views
├── audit/                    # system log and audit events
├── security/                 # JWT filters, handlers and shared security infrastructure
├── configuration/            # Spring configuration and bootstrap configuration
├── observability/
├── demo/
└── common/                   # shared API envelope, errors and genuinely shared primitives
```

Each business domain owns its relevant controllers, request/response DTOs, entities, mappers, repositories, application services and domain exceptions. Do not create empty subpackages merely to match the diagram; add only packages used by that domain. Keep the existing public API paths stable during package moves.

## Domain ownership and dependencies

| Domain | Owns |
| --- | --- |
| employee | Employee lifecycle, employee profile data, statutory identifiers and employee-facing staff operations |
| department | Department records and department assignment lookup |
| attendance | Check-in/out, attendance history, status and attendance rules |
| leave | Leave requests, balances, approval and cancellation transitions |
| payroll | Payroll generation, snapshots, statutory calculations and payslips |
| performance | Performance reviews and employee review workflows |
| notification | Notification persistence, delivery state and notification preferences. The service contract and implementation now live in `com.ems.notification.service`; notification REST controllers depend on that domain-owned contract. |
| announcement | Company announcements and employee visibility |
| identity | User administration, credentials, account status, roles, authentication and authorization assignments |
| company | Company profile and organization-wide settings |
| reporting | Read models and report composition across domains |
| audit | Audit/system event persistence and query operations |

Dependency rules:

1. A domain owns writes to its own aggregates and tables. Other domains must not write through its repository.
2. Cross-domain operations should use an application-service interface or a narrow read-only query/projection. Do not inject another domain's repository directly.
3. Prefer identifiers and DTO/projection types at domain boundaries. Existing JPA relationships may remain during the incremental migration; do not introduce a broad persistence rewrite as part of package moves.
4. Avoid cyclic service dependencies. If two domains require each other, extract a narrow shared contract or coordinate the workflow in an application service.
5. `common` is not a dumping ground. Move a type there only when it is genuinely domain-neutral and used by multiple domains.
6. Security, configuration, observability, audit infrastructure and exception translation remain cross-cutting concerns. Domain-specific audit events may still be emitted by the owning domain.

## Test package map and taxonomy

Mirror the business domain in `src/test/java/com/ems`:

```text
com.ems
├── testsupport/
│   ├── postgres/              # shared PostgreSQL 18 Testcontainers configuration
│   ├── fixtures/              # deterministic builders and synthetic data
│   └── security/              # reusable JWT/user test helpers
├── employee/
│   ├── unit/
│   ├── integration/
│   ├── security/
│   └── persistence/
├── department/
│   ├── unit/
│   ├── integration/
│   ├── security/
│   └── persistence/
├── attendance/
├── leave/
├── payroll/
├── performance/
├── notification/
├── announcement/
├── identity/
├── reporting/
└── ...
```

Use only the test-purpose packages that a domain needs. Tests should be named by behavior and scenario, for example `DepartmentServiceTest`, `DepartmentApiSecurityIntegrationTest`, and `DepartmentPostgresPersistenceIntegrationTest`. Keep unit tests fast and isolated with Mockito where appropriate. Use PostgreSQL Testcontainers for database behavior, Liquibase migrations, constraints, transaction semantics and concurrency. Shared fixtures belong in `testsupport`; domain-specific fixtures stay with that domain's tests.

All PostgreSQL integration tests must remain part of `mvn verify`. Required suites must not be silently skipped, use external databases, or share mutable production data.

## Incremental migration sequence

1. Document and agree the package/dependency rules (this document).
2. Migrate one low-risk domain, including production classes, imports, and its tests, in one focused PR.
3. Add architecture/package tests where practical and verify Spring component/entity/repository scanning still discovers the moved classes.
4. Move remaining domains one at a time, updating imports and test packages in the same PR.
5. Keep security and database changes separate from package-only PRs. Permission-model and Liquibase schema work must be independently reviewed and tested.

## Definition of done for each domain move

- No duplicate old/new classes remain.
- All imports and package declarations are updated.
- Component scanning, entity scanning, repository scanning and Spring Security behavior remain correct.
- REST routes, JSON contracts, authorization and persistence behavior are unchanged.
- Tests move with the domain and remain discoverable by Maven.
- `mvn verify` and all CI checks pass.
- Documentation reflects the actual migrated package map.

## Verified current repository baseline (December 2026)

The shared `com.ems.controller` package now retains only `MeController`, which is an intentional cross-domain self-service API composition boundary. Authentication and user-administration endpoints are owned by `com.ems.identity.controller`; the user-administration application service now lives in `com.ems.identity.service`. System-log queries are owned by `com.ems.audit.controller`.

The source tree is currently a hybrid, not yet fully domain-oriented:

- Shared technical-layer packages still exist for `controller`, `dto`, `entity`, `mapper`, `repository`, and `service`.
- Cross-cutting packages include `config`, `security`, `observability`, `exception`, and `storage`.
- Domain packages exist for `employee`, `department`, `announcement`, `attendance`, `performance`, `payroll`, `identity`, `access`, `company`, and `audit`. The company profile application service now lives in `com.ems.company.service` and has a focused unit-test package. The announcement service contract and implementation now live in `com.ems.announcement.service`, with service-method security integration coverage grouped under the announcement test package. The access-administration application service now lives in `com.ems.access.service`, with its unit and integration tests aligned to the domain. Domain-owned HTTP controllers include announcement, attendance, performance, payroll (including payslip PDF), identity (authentication and user administration), access (bundle/role administration), company (company profile), and audit (system-log queries). The user-administration service contract and implementation now live in `com.ems.identity.service`; user lifecycle unit and service-method security tests are grouped with the identity domain. The Kenyan statutory payroll calculator and payslip PDF service contract/implementation now live in `com.ems.payroll.service`, with calculator and PDF rendering tests grouped under payroll. The employee and department controllers are also domain-owned. Related persistence entities, repositories, DTOs and services are still partly in shared technical-layer packages and remain migration candidates; these controller moves do not imply their full domains are complete. Domain-focused tests also exist for attendance, department, employee, identity, leave, notification, payroll, and performance. The statutory remittance report service unit test is grouped under `com.ems.report.unit`. Employee self-service photo response coverage is grouped under `com.ems.employee.unit`; attendance self-service controller unit coverage is grouped under `com.ems.attendance.unit`; payroll self-service payslip ownership unit coverage is grouped under `com.ems.payroll.unit`; PDF controller unit coverage is grouped in the same payroll unit-test package; bearer-token, authorization and persistence scenarios remain under their domain integration/security packages.
- The department architecture test now enforces that classes in `com.ems.department.service..` do not depend directly on other domains' Spring Data repository packages; keep this rule aligned with the cross-domain application-service/read-only projection boundary above. This is an initial, department-specific guardrail, not yet a repository-wide boundary audit.
- Root-level tests currently cover application bootstrap, migration/cutover, security, reports and cross-domain workflows. Shared Testcontainers setup remains in a root test-support class.

The payroll HTTP controller, statutory calculator and payslip PDF service are domain-owned, but the main payroll application service contract (`PayrollService`) and implementation (`PayrollServiceImpl`) remain in the shared `com.ems.service.interfaces` and `com.ems.service.impl` packages. The focused dependency inventory is recorded in `docs/PAYROLL_SERVICE_MIGRATION_INVENTORY.md`. Treat that inventory as a starting point only: complete a repository-wide production and test reference audit before moving either class, and move the service and its tests together in a package-only PR.

The package map above is the target, not a claim that these migrations are complete. Do not create empty folders simply to match the diagram.

## Additional dependency guardrails

- A domain must not import another domain's Spring Data repository or mutate another domain's aggregate directly.
- Cross-domain commands go through a narrow application-facing interface; read-only cross-domain data should use an explicit query/projection.
- Do not move domain-specific behavior into `common` to bypass a dependency decision.
- Keep controller authorization and service-level ownership invariants intact during package moves.
- Keep storage-provider implementations and filesystem/object-store configuration outside business domains; domains depend on the storage port only.

## Migration sequencing detail

Use the existing department package and architecture test as the first reference point. Review and strengthen it before moving another domain. Complete the employee package boundary next, then move attendance and leave separately. Payroll and performance follow as separate changes because of their financial and permission-sensitive behavior. Notification and announcement follow after recipient scoping is verified. Identity/access remain isolated from ordinary business domains.

Every package-move PR must include a before/after package inventory, preserve API and database behavior, move the relevant tests in the same change, and pass the full Maven/PostgreSQL Testcontainers suite plus the production Docker image build. Keep schema, authorization-policy and business-rule changes in separate PRs.

This document is an architecture plan; issue #133 remains open until a domain is migrated end-to-end and the remaining domains are incrementally completed.
