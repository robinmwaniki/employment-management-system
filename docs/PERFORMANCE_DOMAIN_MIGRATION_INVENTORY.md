# Performance Domain Migration Inventory

Status: source-tree inventory only; not a complete reference/dependency audit.

## Production source locations

| Responsibility | Current location |
| --- | --- |
| HTTP controller | `com.ems.performance.controller.PerformanceController` |
| Request DTO | `com.ems.dto.request.PerformanceRequest` |
| Response DTO | `com.ems.dto.response.PerformanceResponse` |
| Entity | `com.ems.entity.PerformanceReview` |
| Mapper | `com.ems.mapper.PerformanceMapper` |
| Repository | `com.ems.repository.PerformanceRepository` |
| Service contract | `com.ems.service.interfaces.PerformanceService` |
| Service implementation | `com.ems.service.impl.PerformanceServiceImpl` |

The HTTP controller is domain-owned. The DTOs, entity, mapper, repository and application service remain in shared technical-layer packages.

## Test tree snapshot

- Unit test visible in the tree: `com.ems.performance.unit.PerformanceServiceUuidUpdateTest`.
- Additional performance integration/security test packages exist. Their source was intentionally not inspected as part of this documentation-only inventory.
- This path snapshot is not a coverage assessment and does not claim that the listed unit test is the only performance test.

## Migration considerations

1. Complete a repository-wide production and test reference audit before moving shared types, including JPA relationships, repository consumers, service dependencies and Spring Data discovery.
2. Keep any package move behavior-preserving. Do not change review workflows, scoring, employee ownership, API routes, JSON contracts, authorization, transactions or schema mappings in the same PR.
3. Move service contract, implementation and relevant tests together; cross-domain consumers should use a narrow application-service contract rather than the performance repository.
4. Verify component/entity/repository scanning and the full Maven/PostgreSQL Testcontainers suite after a move.
5. Update the architecture baseline only after an end-to-end migration is complete and CI passes.

This document records visible repository paths, not a complete dependency graph or readiness sign-off. No production code or behavior is changed.
