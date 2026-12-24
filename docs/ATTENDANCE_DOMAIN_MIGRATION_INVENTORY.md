# Attendance domain migration inventory

## Scope

This inventory records the attendance-related package placement visible in the repository tree on `develop`. It is a package-location snapshot, not a full source-reference audit and not evidence that attendance has been migrated end-to-end.

## Domain-owned production placement

- `com.ems.attendance.controller.AttendanceController`

## Shared production placement

Attendance-related classes still present in shared technical-layer packages:

- DTOs: `com.ems.dto.request.AttendanceRequest`, `com.ems.dto.response.AttendanceResponse`
- Persistence model: `com.ems.entity.Attendance`, `com.ems.entity.AttendanceStatus`
- Mapper: `com.ems.mapper.AttendanceMapper`
- Repository: `com.ems.repository.AttendanceRepository`
- Application service contract and implementation: `com.ems.service.interfaces.AttendanceService`, `com.ems.service.impl.AttendanceServiceImpl`

These paths identify candidates for a future domain move; they do not establish that the classes are safe to relocate independently. Before moving them, audit all production and test references, JPA relationships, repository inheritance, Spring component/repository discovery, and cross-domain consumers. Preserve existing attendance calculations, API routes and payloads, database mappings, and transaction behavior.

## Test package baseline

The attendance-focused test tree contains:

- Unit coverage: `com.ems.attendance.unit.MeControllerAttendanceTest`
- Persistence integration coverage: `com.ems.attendance.integration.persistence.AttendancePostgresIntegrityIntegrationTests`
- Persistence integration coverage: `com.ems.attendance.integration.persistence.AttendancePostgresOptimisticLockIntegrationTests`
- Additional attendance integration coverage is organized under `com.ems.attendance.integration.security`.
- A self-service bearer integration test also remains under the shared `com.ems.integration.security` package.

This is a location inventory only. Security-focused tests and authentication/authorization behavior are explicitly outside the scope of this documentation change and must remain untouched during package-only work.

## Recommended migration sequence

1. Complete a source-level reference audit for the shared attendance DTOs, entity/status type, mapper, repository, and service contract/implementation.
2. Identify every cross-domain consumer and decide which narrow application-service contract or read-only projection should remain at the boundary.
3. Move the attendance application service, its owned persistence artifacts, and relevant non-security tests in a focused package-only PR once the audit is complete.
4. Keep API, database schema, attendance business rules, and authorization-policy changes separate from the package move.
5. Verify Spring scanning and PostgreSQL integration coverage after the move.

## Relationship to issue #133

This inventory supplements `docs/DOMAIN_ARCHITECTURE.md`, the department inventory, and the employee inventory. It does not close issue #133; attendance remains partially organized by technical layer until its production classes and relevant tests are migrated and verified end-to-end.
