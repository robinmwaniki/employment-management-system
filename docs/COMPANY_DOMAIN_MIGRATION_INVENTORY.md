# Company Domain Migration Inventory

Status: source-tree inventory only; not a complete reference or dependency audit.

## Production source locations

| Responsibility | Current location |
| --- | --- |
| HTTP controller | `com.ems.company.controller.CompanyProfileController` |
| Request DTO | `com.ems.dto.request.CompanyProfileRequest` |
| Response DTO | `com.ems.dto.response.CompanyProfileResponse` |
| Entity | `com.ems.entity.CompanyProfile` |
| Repository | `com.ems.repository.CompanyProfileRepository` |
| Service implementation | `com.ems.company.service.CompanyProfileServiceImpl` |

The controller and service implementation are company-domain-owned. The DTOs, entity and repository remain in shared technical-layer packages. The tree snapshot does not show a separate company service interface; do not infer whether one is needed without examining call sites and the current application contract.

## Test tree snapshot

- Unit test: `com.ems.company.unit.CompanyProfileServiceTest`.

This is a path inventory, not a coverage assessment.

## Migration prerequisites

1. Audit production and test references to the DTOs, entity and repository, including JPA relationships and Spring Data repository discovery.
2. Identify cross-domain consumers and decide whether they need a narrow read/application contract before moving the repository.
3. Preserve company profile API routes, JSON contracts, validation, persistence mappings and update semantics.
4. Move relevant tests with the production types and run the full Maven/PostgreSQL Testcontainers suite.
5. Update the architecture baseline only after an end-to-end migration is verified.

No application code, schema or runtime behavior is changed by this document.
