# Leave Domain Migration Inventory

Status: source-tree inventory only; not a complete reference/dependency audit.

## Production source locations

| Responsibility | Current location |
| --- | --- |
| HTTP controller | `com.ems.leave.controller.LeaveController` |
| Request DTO | `com.ems.dto.request.LeaveRequest` |
| Response DTO | `com.ems.dto.response.LeaveResponse` |
| Entity | `com.ems.entity.LeaveRequestEntity` |
| Status/type enums | `com.ems.entity.LeaveStatus`, `com.ems.entity.LeaveType` |
| Mapper | `com.ems.mapper.LeaveMapper` |
| Repository | `com.ems.repository.LeaveRepository` |
| Service contract | `com.ems.service.interfaces.LeaveService` |
| Service implementation | `com.ems.service.impl.LeaveServiceImpl` |

The controller is already domain-owned. The DTOs, persistence model, mapper, repository and application service remain in shared technical-layer packages.

## Test tree snapshot

- Persistence integration test: `com.ems.leave.integration.persistence.LeaveOverlapPostgresIntegrationTests`.
- Additional leave integration/security test packages exist. Their source was intentionally not inspected as part of this documentation-only inventory.
- No conclusion is made here about the completeness of leave unit, API, persistence or workflow coverage.

## Migration considerations

1. Before moving any shared class, audit all production and test references, including cross-domain service consumers, JPA relationships, repository inheritance and Spring Data discovery.
2. Keep the package move behavior-preserving: do not change leave eligibility, balance calculations, approval/cancellation transitions, API routes, JSON contracts, authorization, transactions or schema mappings in the same change.
3. Move the service contract and implementation with their tests; keep cross-domain consumers on a narrow application-service boundary rather than importing the leave repository.
4. Verify component/entity/repository scanning and PostgreSQL Testcontainers coverage after any move.
5. Update the architecture baseline only after the migration is complete and CI passes.

This inventory records paths visible in the repository tree. It does not establish that the listed classes are the only references or that the domain is ready to move. No production code or behavior is changed by this document.
