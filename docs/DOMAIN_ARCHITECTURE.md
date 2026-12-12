# EMS Domain-Oriented Package Architecture

## Purpose

EMS is a modular monolith. Organize code around business capabilities rather than technical layers so a domain's HTTP API, application rules, persistence, and tests can be understood together. This is an incremental refactor: preserve existing REST routes, JSON payloads, authorization, Liquibase history, database mappings, and runtime behavior.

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
| notification | Notification persistence, delivery state and notification preferences |
| announcement | Company announcements and employee visibility |
| identity | Users, credentials, account status, roles, authentication and authorization assignments |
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
