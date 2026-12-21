# Payroll application service migration inventory

## Scope

This inventory supports the incremental package migration in #133. It is not a completed repository-wide reference audit or a change to payroll behavior.

## Current placement

- `com.ems.service.interfaces.PayrollService`: payroll application contract.
- `com.ems.service.impl.PayrollServiceImpl`: implementation, currently a Spring service.
- `com.ems.payroll.service`: statutory calculator and payslip PDF service.
- `com.ems.payroll.controller.PayrollController`: payroll HTTP API.
- `com.ems.controller.MeController`: cross-domain self-service composition.

## Known consumers

| Consumer | Dependency |
| --- | --- |
| PayrollController | PayrollService |
| MeController | PayrollService |
| attendance/unit/MeControllerAttendanceTest | PayrollService |
| employee/unit/MeControllerPhotoResponseTest | PayrollService |
| integration/security/PayrollPermissionAuthorizationIntegrationTest | PayrollService |
| payroll/unit/MeControllerPayslipOwnershipTest | PayrollService |
| payroll/integration/persistence/PayrollGenerationPostgresIntegrationTests | PayrollServiceImpl |

Test paths in the table are relative to `src/test/java/com/ems`. This list covers inspected consumers, not an exhaustive reference search. Reconcile all references in production and test sources before moving the classes.

## Implementation dependencies

The implementation currently uses employee, payroll and user repositories, the system log and email services, and the Kenyan payroll calculator. These dependencies should remain unchanged in a package-only migration. Cross-domain repository access is a separate architectural follow-up, not a reason to change business rules in the same PR.

## Proposed move

Move the contract and implementation to `com.ems.payroll.service`, update all imports, and remove the old copies. Keep the cross-domain self-service controller in place. Preserve public routes, request and response contracts, authorization annotations, transaction boundaries, calculations, notifications and persistence mappings.

## Verification

- Search all production and test sources for old fully qualified names and reconcile every reference.
- Confirm Spring discovers the service and Maven discovers the existing tests.
- Run the complete Maven verification, PostgreSQL integration suites and Docker image build.
- Keep schema changes and payroll business-rule changes out of the migration.
- Update the architecture baseline after the move is verified.
