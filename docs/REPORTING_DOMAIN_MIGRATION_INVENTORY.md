# Reporting Domain Migration Inventory

Status: source-tree inventory only; not a complete dependency, query-ownership or data-access audit.

## Production source locations

| Responsibility | Current location |
| --- | --- |
| Dashboard controller | `com.ems.report.controller.DashboardRestController` |
| Report controller | `com.ems.report.controller.ReportController` |
| Dashboard service contract | `com.ems.report.service.DashboardService` |
| Dashboard service implementation | `com.ems.report.service.DashboardServiceImpl` |
| Report service contract | `com.ems.report.service.ReportService` |
| Report service implementation | `com.ems.report.service.ReportServiceImpl` |
| Statutory remittance report service | `com.ems.report.service.StatutoryRemittanceReportService` |
| Dashboard response DTO | `com.ems.dto.response.DashboardResponse` |
| Report response DTO | `com.ems.dto.response.ReportResponse` |
| Statutory remittance response DTO | `com.ems.dto.response.StatutoryRemittanceReportResponse` |

Controllers and services are already grouped under `com.ems.report`. Response DTOs remain in the shared DTO package.

## Test tree snapshot

- Architecture test: `com.ems.architecture.ReportArchitectureTest`.
- Unit test: `com.ems.report.unit.StatutoryRemittanceReportServiceTest`.
- Other report integration test packages exist; their source was not inspected for this inventory.

## Migration considerations

1. Reporting is a cross-domain read/composition capability. Audit every query and service dependency before moving response models or changing data access.
2. Prefer read-only projections or narrow application contracts over direct access to another domain's repository.
3. Preserve report filters, aggregation semantics, payroll/statutory calculations, API routes, JSON contracts and export formats.
4. Keep query optimization, authorization, financial calculation and schema changes separate from package-only moves.
5. Move relevant tests with the affected code and run the full Maven/PostgreSQL Testcontainers suite.
6. Update the architecture baseline only after a verified migration.

This inventory records visible source paths and does not certify the correctness or completeness of reporting dependencies. No application code or runtime behavior is changed.
