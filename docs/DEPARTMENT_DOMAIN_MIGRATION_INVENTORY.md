# Department domain migration inventory

## Scope

This inventory records the verified department package baseline on `develop`. It is a focused snapshot, not a repository-wide reference audit and not a claim that the department domain is fully migrated.

## Domain-owned production classes

- `com.ems.department.controller.DepartmentController`
- `com.ems.department.dto.request.DepartmentRequest`
- `com.ems.department.dto.response.DepartmentResponse`
- `com.ems.department.mapper.DepartmentMapper`
- `com.ems.department.repository.DepartmentRepository`
- `com.ems.department.service.DepartmentService`
- `com.ems.department.service.DepartmentServiceImpl`

The department controller, DTOs, mapper and application service are domain-owned. The controller continues to expose the existing `/api/departments` routes.

## Compatibility and remaining shared placement

- `com.ems.entity.Department` remains in the shared entity package.
- `com.ems.repository.DepartmentRepository` remains as a `@NoRepositoryBean` compatibility contract.
- The domain repository currently extends that compatibility contract.
- `SystemLogService` remains a shared cross-cutting application service dependency.

Do not move the entity or compatibility repository until all production and test references, JPA relationships, repository inheritance, and Spring Data discovery implications have been audited. A package-only migration must not change table mappings, identifier behavior, API payloads, or persistence semantics.

## Test baseline

- Unit coverage: `com.ems.department.unit.DepartmentServiceImplTest`.
- Department integration coverage is organized below `com.ems.department.integration`.
- Architecture rules are maintained in `com.ems.architecture.DepartmentArchitectureTest`.

The architecture test establishes initial controller/service/mapper/DTO dependency constraints and a department-service rule against direct dependencies on other domains' repository packages. These are incremental guardrails, not a complete architecture audit.

## Next migration step

Before moving the shared `Department` entity or removing the compatibility repository, complete a repository-wide production and test reference audit and document every consumer. Then migrate the entity/repository and affected tests together in a focused PR, preserving the existing schema and runtime behavior. Keep unrelated domain logic and API changes out of that PR.
