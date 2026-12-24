# Announcement Domain Migration Inventory

Status: source-tree inventory only. This is not a recipient-visibility, authorization or dependency audit.

## Production source locations

| Responsibility | Current location |
| --- | --- |
| HTTP controller | `com.ems.announcement.controller.AnnouncementController` |
| Request DTO | `com.ems.dto.request.AnnouncementRequest` |
| Response DTO | `com.ems.dto.response.AnnouncementResponse` |
| Entity | `com.ems.entity.Announcement` |
| Mapper | `com.ems.mapper.AnnouncementMapper` |
| Repository | `com.ems.repository.AnnouncementRepository` |
| Service contract | `com.ems.announcement.service.AnnouncementService` |
| Service implementation | `com.ems.announcement.service.AnnouncementServiceImpl` |

The announcement controller and service are domain-owned. The DTOs, entity, mapper and repository remain in shared technical-layer packages.

## Test tree snapshot

- Unit test: `com.ems.announcement.unit.AnnouncementServicePublicIdTest`.
- Announcement integration test packages exist; their source was not inspected for this inventory.

## Migration prerequisites

1. Verify employee recipient scoping and announcement visibility rules before moving or changing persistence code.
2. Audit production and test references, JPA relationships, repository consumers and Spring Data discovery.
3. Keep package migration separate from changes to announcement publishing, visibility, permissions, API contracts and schema.
4. Move relevant tests with production types and run the full Maven/PostgreSQL Testcontainers suite.
5. Update the architecture baseline only after a verified end-to-end migration.

This path inventory does not establish migration readiness. No application code or runtime behavior is changed.
