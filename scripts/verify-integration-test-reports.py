#!/usr/bin/env python3
"""Fail CI when required PostgreSQL integration suites are missing or skipped."""

from pathlib import Path
import sys
import xml.etree.ElementTree as ET

REPORT_DIR = Path("target/surefire-reports")
REQUIRED_SUITES = {
    "AttendancePostgresIntegrityIntegrationTests",
    "AttendancePostgresOptimisticLockIntegrationTests",
    "EmployeeDepartmentPostgresIntegrityIntegrationTests",
    "EmployeeLifecyclePostgresIntegrationTests",
    "LeaveOverlapPostgresIntegrationTests",
    "LeaveWorkflowPostgresIntegrationTests",
    "PayrollGenerationPostgresIntegrationTests",
    "PayrollPostgresOptimisticLockIntegrationTests",
    "PayrollPostgresSnapshotIntegrationTests",
    "LiquibaseFreshDatabaseIntegrationTests",
    "LiquibaseFlywayCutoverTests",
    "LegacySchemaMigrationTests",
    "WorkflowConcurrencyIntegrationTests",
}


def main() -> int:
    reports = sorted(REPORT_DIR.glob("TEST-*.xml"))
    if not reports:
        print(f"ERROR: no Surefire XML reports found in {REPORT_DIR}", file=sys.stderr)
        return 1

    observed = set()
    failures = []
    for report in reports:
        try:
            root = ET.parse(report).getroot()
        except ET.ParseError as error:
            failures.append(f"{report}: invalid XML ({error})")
            continue

        suite_name = root.attrib.get("name", "")
        simple_name = suite_name.rsplit(".", 1)[-1]
        if simple_name not in REQUIRED_SUITES:
            continue

        observed.add(simple_name)
        tests = int(root.attrib.get("tests", "0"))
        skipped = int(root.attrib.get("skipped", "0"))
        failed = int(root.attrib.get("failures", "0"))
        errors = int(root.attrib.get("errors", "0"))

        if tests == 0:
            failures.append(f"{simple_name}: suite reported zero tests")
        if skipped:
            failures.append(f"{simple_name}: {skipped} test(s) were skipped")
        if failed or errors:
            failures.append(
                f"{simple_name}: {failed} failure(s), {errors} error(s)"
            )

    missing = sorted(REQUIRED_SUITES - observed)
    if missing:
        failures.append("Required integration suites missing: " + ", ".join(missing))

    if failures:
        print("Required PostgreSQL integration-test verification failed:")
        for failure in failures:
            print(f" - {failure}")
        return 1

    print(
        f"Verified {len(observed)} required PostgreSQL/Liquibase integration "
        "suites: present, executed, and not skipped."
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
