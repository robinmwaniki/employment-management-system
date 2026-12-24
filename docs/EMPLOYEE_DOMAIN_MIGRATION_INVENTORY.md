# Employee domain migration inventory

## Scope

This inventory records the employee package placement visible on `develop`. It is a package-tree snapshot only. It does not claim that the employee domain is fully migrated or that all class references have been audited.

## Domain-owned production classes

- `com.ems.employee.controller.EmployeeController`
- `com.ems.employee.dto.request.EmployeeRequest`
- `com.ems.employee.dto.response.EmployeeResponse`
- `com.ems.employee.mapper.EmployeeMapper`

## Shared production placement

The following employee-related persistence and application-service classes remain in shared technical-layer packages:

- `com.ems.entity.Employee`
- `com.ems.entity.EmployeePhoto`
- `com.ems.repository.EmployeeRepository`
- `com.ems.repository.EmployeePhotoRepository`
- `com.ems.service.interfaces.EmployeeService`
- `com.ems.service.impl.EmployeeServiceImpl`

Their presence in shared packages is a verified package-tree observation, not a statement that they can be moved independently. Before any move, inspect all production and test references, JPA relationships, repository inheritance, Spring Data discovery, and cross-domain service dependencies. Keep any eventual move separate from changes to employee lifecycle behavior, API contracts, or authorization policy.

## Test package baseline

The current employee test package includes:

- Unit: `com.ems.employee.unit.service.EmployeeServiceImplTest`
- Unit: `com.ems.employee.unit.MeControllerPhotoResponseTest`
- Persistence integration: `com.ems.employee.persistence.EmployeeDepartmentPostgresIntegrityIntegrationTests`
- PostgreSQL lifecycle integration: `com.ems.employee.integration.persistence.EmployeeLifecyclePostgresIntegrationTests`
- Additional integration tests are organized under `com.ems.employee.integration.security`.

This inventory records test locations only. Security-focused tests and behavior are out of scope for this package inventory and must not be altered as part of a package-only migration.

## Migration readiness

The employee controller, request/response DTOs, and mapper are already under the employee domain package. The entity, repositories, and primary application service remain shared. The next safe step is a dedicated reference audit of those shared classes, followed by a narrowly scoped package-only migration only when every dependency and framework-scanning implication is understood.

Preserve existing routes, JSON contracts, database mappings, employee lifecycle behavior, and authorization behavior. Move relevant non-security tests with their production classes in the same focused change; keep security behavior and its tests untouched.

## Relationship to issue #133

This file supplements `docs/DOMAIN_ARCHITECTURE.md` and the department inventory. It is a baseline for planning, not completion evidence. Issue #133 remains open until domains are migrated end-to-end in incremental, independently verified changes.
