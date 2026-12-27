# EMS Test Package Layout Inventory

## Purpose and limits

This is a point-in-time inventory of the visible Java test package layout on `develop`. It supports issue #133 by showing where domain-focused unit and PostgreSQL persistence tests currently live and which shared tests remain at the root package.

This is not a test-quality assessment, coverage report, or complete reference audit. The counts are file counts, not test-method counts. Integration suites outside the `persistence` purpose package are intentionally not classified here. Security-focused test files are outside this inventory's scope.

## Domain-focused unit and persistence test files

| Domain package | Unit test files | Persistence test files |
| --- | ---: | ---: |
| `access` | 1 | 0 |
| `announcement` | 1 | 0 |
| `attendance` | 1 | 2 |
| `company` | 1 | 0 |
| `department` | 1 | 0 |
| `employee` | 2 | 2 |
| `identity` | 1 | 0 |
| `leave` | 0 | 1 |
| `notification` | 1 | 0 |
| `payroll` | 4 | 3 |
| `performance` | 1 | 0 |
| `report` | 1 | 0 |
| **Total** | **15** | **8** |

The `report` package currently uses the singular package name `com.ems.report`; the target architecture documentation uses “reporting” as the business capability label. Do not rename the package as part of this documentation-only inventory.

## Representative domain-owned unit tests

- `access/unit/AccessAdministrationServiceTest`
- `announcement/unit/AnnouncementServicePublicIdTest`
- `attendance/unit/MeControllerAttendanceTest`
- `company/unit/CompanyProfileServiceTest`
- `department/unit/DepartmentServiceImplTest`
- `employee/unit/MeControllerPhotoResponseTest`
- `employee/unit/service/EmployeeServiceImplTest`
- `identity/unit/UserAdministrationServiceUuidTest`
- `notification/unit/EmailServiceImplTest`
- `payroll/unit/KenyanPayrollCalculatorTest`
- `payroll/unit/MeControllerPayslipOwnershipTest`
- `payroll/unit/PdfControllerTest`
- `payroll/unit/PdfServiceImplTest`
- `performance/unit/PerformanceServiceUuidUpdateTest`
- `report/unit/StatutoryRemittanceReportServiceTest`

## Shared root-level tests and support

The root `com.ems` test package contains cross-cutting application, migration and shared test-support files. The following non-security files remain there because their scope is broader than one business domain:

- `EmployeeManagementSystemApplicationTests` — application bootstrap context.
- `LegacySchemaMigrationTests` — legacy migration behavior.
- `LiquibaseFlywayCutoverTests` — migration-engine cutover behavior.
- `LiquibaseFreshDatabaseIntegrationTests` — fresh database migration behavior.
- `TestcontainersConfiguration` — shared PostgreSQL Testcontainers setup.
- `WorkflowConcurrencyIntegrationTests` — cross-domain workflow concurrency scenarios.

Keep shared Testcontainers configuration in a common test-support location when that package is introduced. Keep migration and application bootstrap tests at a cross-cutting level unless their ownership becomes domain-specific. Do not move a root-level test merely to reduce the root package file count.

## Migration guidance

1. Keep domain unit tests alongside the domain service or behavior they verify.
2. Keep PostgreSQL persistence tests with the domain whose tables and invariants they exercise.
3. Keep genuinely cross-domain workflow, application bootstrap and migration-cutover tests in a shared integration/support package.
4. Move a test only with a clearly identified owning domain and its production change, or as a standalone package-only change with a verified reference audit.
5. Preserve Maven test discovery and Testcontainers reuse; validate with the full `mvn verify` suite.
6. Do not alter test assertions, authorization behavior, database migration behavior or runtime code as part of a package-only move.

## Relationship to issue #133

The domain package inventories are indexed in [DOMAIN_MIGRATION_INVENTORY_INDEX.md](DOMAIN_MIGRATION_INVENTORY_INDEX.md), and the target package/test taxonomy is documented in [DOMAIN_ARCHITECTURE.md](DOMAIN_ARCHITECTURE.md). This snapshot supplements those documents; it does not satisfy the remaining end-to-end domain migration acceptance criteria. Issue #133 remains open.
