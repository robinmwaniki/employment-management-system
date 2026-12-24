# Notification Domain Migration Inventory

Status: source-tree inventory only. This is not a recipient-scoping, privacy, authorization or dependency audit.

## Production source locations

| Responsibility | Current location |
| --- | --- |
| HTTP controller | `com.ems.notification.controller.NotificationApiController` |
| Request DTO | `com.ems.dto.request.NotificationRequest` |
| Response DTO | `com.ems.dto.response.NotificationResponse` |
| Entity | `com.ems.entity.Notification` |
| Mapper | `com.ems.mapper.NotificationMapper` |
| Repository | `com.ems.repository.NotificationRepository` |
| Service contract | `com.ems.notification.service.NotificationService` |
| Service implementation | `com.ems.notification.service.NotificationServiceImpl` |

The notification controller and service are already domain-owned. The DTOs, entity, mapper and repository remain in shared technical-layer packages.

## Test tree snapshot

- Architecture test: `com.ems.architecture.NotificationArchitectureTest`.
- Unit test visible in the tree: `com.ems.notification.unit.EmailServiceImplTest`.
- Additional notification integration test packages exist; their source was not inspected for this inventory.

## Migration prerequisites

1. Verify recipient scoping and data visibility rules before moving or changing notification persistence code.
2. Audit all production and test references, entity relationships, repository consumers and Spring Data discovery.
3. Keep package migration separate from notification delivery, eventing, recipient selection, privacy, authorization and schema changes.
4. Move relevant tests with their production types and run the full Maven/PostgreSQL Testcontainers suite.
5. Update this inventory only after a verified end-to-end migration.

No application code or runtime behavior is changed by this document.
