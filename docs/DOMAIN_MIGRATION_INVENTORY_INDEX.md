# EMS Domain Migration Inventory Index

This index tracks the incremental package inventory work for issue #133. An inventory is a repository-tree snapshot and migration planning aid; it is not proof that a domain is fully migrated or that all references have been audited.

## Domain inventories

| Domain | Inventory | Current state |
| --- | --- | --- |
| Department | [Department inventory](DEPARTMENT_DOMAIN_MIGRATION_INVENTORY.md) | Merged into `develop` (PR #412) |
| Employee | [Employee inventory](EMPLOYEE_DOMAIN_MIGRATION_INVENTORY.md) | Merged into `develop` (PR #413) |
| Attendance | [Attendance inventory](ATTENDANCE_DOMAIN_MIGRATION_INVENTORY.md) | Merged into `develop` (PR #414) |
| Leave | [Leave inventory](LEAVE_DOMAIN_MIGRATION_INVENTORY.md) | Merged into `develop` (PR #415) |
| Performance | [Performance inventory](PERFORMANCE_DOMAIN_MIGRATION_INVENTORY.md) | Merged into `develop` (PR #416) |
| Notification | [Notification inventory](NOTIFICATION_DOMAIN_MIGRATION_INVENTORY.md) | Merged into `develop` (PR #417) |
| Announcement | [Announcement inventory](ANNOUNCEMENT_DOMAIN_MIGRATION_INVENTORY.md) | Merged into `develop` (PR #418) |
| Company | [Company inventory](COMPANY_DOMAIN_MIGRATION_INVENTORY.md) | Merged into `develop` (PR #419) |
| Reporting | [Reporting inventory](REPORTING_DOMAIN_MIGRATION_INVENTORY.md) | Merged into `develop` (PR #420) |
| Payroll | [Payroll inventory](PAYROLL_SERVICE_MIGRATION_INVENTORY.md) | Partial service dependency inventory; not exhaustive |

## Interpretation and next steps

- The inventories record visible package locations; complete production and test reference audits are still required before moving shared classes.
- Keep package-only migrations separate from schema, business-rule, API-contract and authorization changes.
- Move the relevant tests with production classes and preserve Spring component, entity and repository discovery.
- Use PostgreSQL Testcontainers and the full Maven verification suite for persistence-affecting migrations.
- Reporting and payroll require particular care because they compose cross-domain and financial data.
- Identity, access-control and security infrastructure are intentionally not treated as ordinary domain-package migration work in this inventory.
- Issue #133 remains open until the agreed domains are migrated end-to-end, architecture rules are verified, and the documentation reflects the actual codebase.

No application code, API, database schema or runtime behavior is changed by this index.
