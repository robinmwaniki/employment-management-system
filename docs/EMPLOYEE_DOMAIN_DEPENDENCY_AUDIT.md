# Employee Domain Dependency Audit

**Baseline:** `develop`, reviewed 16 December 2026  
**Scope:** Employee lifecycle, employee profile and direct production consumers  
**Status:** Dependency inventory only; no production classes or contracts changed.

## Existing package placement

| Responsibility | Current location | Target location |
| --- | --- | --- |
| REST controller | `com.ems.employee.controller` | unchanged |
| Request/response DTOs | `com.ems.employee.dto` | unchanged |
| Mapper | `com.ems.employee.mapper` | unchanged |
| Employee persistence entity | `com.ems.entity.Employee` | `com.ems.employee.entity` |
| Employee photo entity | `com.ems.entity.EmployeePhoto` | `com.ems.employee.entity` |
| Employee repositories | `com.ems.repository.Employee*` | `com.ems.employee.repository` |
| Employee service contract | `com.ems.service.interfaces.EmployeeService` | `com.ems.employee.service` |
| Employee service implementation | `com.ems.service.impl.EmployeeServiceImpl` | `com.ems.employee.service` |

## Confirmed direct consumers

The following production components currently import or inject the shared employee entity/repository:

| Consumer | Employee dependency | Migration consideration |
| --- | --- | --- |
| `LeaveServiceImpl` | `Employee`, `EmployeeRepository` | Uses pessimistic-lock lookups for leave-period validation and employee-scoped leave queries. |
| `AttendanceServiceImpl` | `Employee`, `EmployeeRepository` | Resolves employee identity for check-in/out and history. |
| `PayrollServiceImpl` | `Employee`, `EmployeeRepository` | Reads salary and employee identity for payroll generation and employee-scoped payslips. Keep financial behavior unchanged. |
| `PerformanceServiceImpl` | `Employee`, `EmployeeRepository` | Associates reviews with employees and scopes employee review reads. |
| `PhotoServiceImpl` | `Employee`, `EmployeeRepository` | Updates the employee photo cache-busting marker and delegates bytes to photo storage. |
| `DashboardServiceImpl` | `EmployeeRepository` | Uses employee counts and salary aggregates for dashboard reporting. |
| `MeController` | `EmployeeService` | Uses the employee application service for authenticated self-service profile operations. |

The employee service also depends on the department domain's repository to resolve department assignment, and on the audit/system-log service to record lifecycle changes. The employee mapper currently maps the department relationship into the employee response.

## Migration constraints

1. Preserve `/api/employees`, all request/response fields, status codes and `@PreAuthorize` expressions.
2. Preserve the `employees` and `employee_photos` table names, columns, identifiers, JPA relationships and optimistic-lock version field. This is a package-only change; do not add Liquibase changes.
3. Preserve the pessimistic-lock repository methods used by leave workflows and the UUID lookup methods used by API clients.
4. Update every production and test import in the same PR. Do not leave compatibility copies of old entity or repository classes.
5. Keep photo byte storage/provider implementations outside the employee domain; the employee service should depend on the existing storage abstraction.
6. Do not let leave, attendance, payroll, performance or reporting take ownership of employee writes. This migration only changes package ownership, not cross-domain business behavior.
7. Confirm Spring entity/repository/component scanning and all PostgreSQL Testcontainers suites with `mvn verify`, then validate the production Docker image build.

## Recommended implementation sequence

1. Move `Employee`, `EmployeePhoto`, `EmployeeRepository` and `EmployeePhotoRepository` together, updating all JPA relationship and query imports.
2. Move the employee service interface and implementation, then update the controller, self-service controller and other callers.
3. Move employee-specific unit, persistence, integration and security tests in the same change.
4. Review the resulting dependency graph. In particular, record the remaining direct repository consumers as follow-up domain-boundary work rather than silently introducing new cross-domain service dependencies in this package-only PR.

## Verification boundary

This inventory is based on the current source files reviewed in `develop`. It is not a claim that all repository references have been exhaustively searched or that the migration is complete. Before implementation, run a repository-wide reference search for the employee entity, repositories and service interfaces and reconcile every result against this list.
