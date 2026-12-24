package com.ems.architecture;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * Enforces package boundaries for domains migrated to the modular-monolith
 * structure. Rules are added incrementally as each domain is migrated.
 */
@AnalyzeClasses(
        packages = "com.ems",
        importOptions = ImportOption.DoNotIncludeTests.class
)
class DepartmentArchitectureTest {

    @ArchTest
    static final ArchRule departmentControllersMustNotAccessRepositories =
            noClasses()
                    .that().resideInAPackage("com.ems.department.controller..")
                    .should().dependOnClassesThat()
                    .resideInAnyPackage(
                            "com.ems.department.repository..",
                            "com.ems.repository..");

    @ArchTest
    static final ArchRule departmentServicesMustNotDependOnControllers =
            noClasses()
                    .that().resideInAPackage("com.ems.department.service..")
                    .should().dependOnClassesThat()
                    .resideInAnyPackage(
                            "com.ems.department.controller..",
                            "com.ems.employee.controller..");

    @ArchTest
    static final ArchRule departmentServicesMustNotAccessOtherDomainRepositories =
            noClasses()
                    .that().resideInAPackage("com.ems.department.service..")
                    .should().dependOnClassesThat()
                    .resideInAnyPackage(
                            "com.ems.employee.repository..",
                            "com.ems.attendance.repository..",
                            "com.ems.leave.repository..",
                            "com.ems.payroll.repository..",
                            "com.ems.performance.repository..",
                            "com.ems.notification.repository..",
                            "com.ems.announcement.repository..",
                            "com.ems.identity.repository..",
                            "com.ems.access.repository..",
                            "com.ems.company.repository..",
                            "com.ems.audit.repository..",
                            "com.ems.report.repository..");

    @ArchTest
    static final ArchRule departmentMappersMustNotDependOnApplicationServices =
            noClasses()
                    .that().resideInAPackage("com.ems.department.mapper..")
                    .should().dependOnClassesThat()
                    .resideInAnyPackage(
                            "com.ems.department.service..",
                            "com.ems.department.repository..",
                            "com.ems.department.controller..",
                            "com.ems.service..",
                            "com.ems.repository..");

    @ArchTest
    static final ArchRule employeeControllersMustNotAccessDomainOrSharedRepositories =
            noClasses()
                    .that().resideInAPackage("com.ems.employee.controller..")
                    .should().dependOnClassesThat()
                    .resideInAnyPackage(
                            "com.ems.employee.repository..",
                            "com.ems.repository..");


    @ArchTest
    static final ArchRule reportControllersMustNotAccessRepositories =
            noClasses()
                    .that().resideInAPackage("com.ems.report.controller..")
                    .should().dependOnClassesThat()
                    .resideInAnyPackage("com.ems.repository..", "com.ems.report.repository..");

    @ArchTest
    static final ArchRule accessControllersMustNotAccessRepositories =
            noClasses()
                    .that().resideInAPackage("com.ems.access.controller..")
                    .should().dependOnClassesThat()
                    .resideInAnyPackage("com.ems.repository..", "com.ems.access.repository..");

    @ArchTest
    static final ArchRule identityControllersMustNotAccessRepositories =
            noClasses()
                    .that().resideInAPackage("com.ems.identity.controller..")
                    .should().dependOnClassesThat()
                    .resideInAnyPackage("com.ems.repository..", "com.ems.identity.repository..");

    @ArchTest
    static final ArchRule companyControllersMustNotAccessRepositories =
            noClasses()
                    .that().resideInAPackage("com.ems.company.controller..")
                    .should().dependOnClassesThat()
                    .resideInAnyPackage("com.ems.repository..", "com.ems.company.repository..");

    @ArchTest
    static final ArchRule applicationServicesMustNotDependOnDomainControllers =
            noClasses()
                    .that().resideInAPackage("com.ems.service..")
                    .should().dependOnClassesThat()
                    .resideInAnyPackage(
                            "com.ems.employee.controller..",
                            "com.ems.department.controller..",
                            "com.ems.report.controller..",
                            "com.ems.identity.controller..",
                            "com.ems.access.controller..",
                            "com.ems.company.controller..");

    @ArchTest
    static final ArchRule employeeMappersMustNotDependOnApplicationServices =
            noClasses()
                    .that().resideInAPackage("com.ems.employee.mapper..")
                    .should().dependOnClassesThat()
                    .resideInAnyPackage(
                            "com.ems.employee.service..",
                            "com.ems.employee.repository..",
                            "com.ems.employee.controller..",
                            "com.ems.service..",
                            "com.ems.repository..");

    @ArchTest
    static final ArchRule departmentDtosMustNotDependOnPersistenceOrApplicationServices =
            noClasses()
                    .that().resideInAPackage("com.ems.department.dto..")
                    .should().dependOnClassesThat()
                    .resideInAnyPackage(
                            "com.ems.department.repository..",
                            "com.ems.repository..",
                            "com.ems.department.service..",
                            "com.ems.service..");

    @ArchTest
    static final ArchRule employeeDtosMustNotDependOnPersistenceOrApplicationServices =
            noClasses()
                    .that().resideInAPackage("com.ems.employee.dto..")
                    .should().dependOnClassesThat()
                    .resideInAnyPackage(
                            "com.ems.employee.repository..",
                            "com.ems.repository..",
                            "com.ems.employee.service..",
                            "com.ems.service..");

    @ArchTest
    static final ArchRule domainMappersMustNotDependOnOtherDomainControllers =
            noClasses()
                    .that().resideInAnyPackage(
                            "com.ems.department.mapper..",
                            "com.ems.employee.mapper..")
                    .should().dependOnClassesThat()
                    .resideInAnyPackage(
                            "com.ems.department.controller..",
                            "com.ems.employee.controller..");
    @ArchTest
    static final ArchRule auditControllersMustNotAccessRepositories =
            noClasses()
                    .that().resideInAPackage("com.ems.audit.controller..")
                    .should().dependOnClassesThat()
                    .resideInAnyPackage("com.ems.repository..", "com.ems.audit.repository..");

    @ArchTest
    static final ArchRule companyControllersMustUseDomainServices =
            noClasses()
                    .that().resideInAPackage("com.ems.company.controller..")
                    .should().dependOnClassesThat()
                    .resideInAPackage("com.ems.service..");

    @ArchTest
    static final ArchRule companyServicesMustNotDependOnControllers =
            noClasses()
                    .that().resideInAPackage("com.ems.company.service..")
                    .should().dependOnClassesThat()
                    .resideInAPackage("com.ems.company.controller..");

    @ArchTest
    static final ArchRule accessControllersMustUseDomainServices =
            noClasses()
                    .that().resideInAPackage("com.ems.access.controller..")
                    .should().dependOnClassesThat()
                    .resideInAPackage("com.ems.security.service..");

    @ArchTest
    static final ArchRule accessServicesMustNotDependOnControllers =
            noClasses()
                    .that().resideInAPackage("com.ems.access.service..")
                    .should().dependOnClassesThat()
                    .resideInAPackage("com.ems.access.controller..");

    @ArchTest
    static final ArchRule announcementControllersMustUseDomainServices =
            noClasses()
                    .that().resideInAPackage("com.ems.announcement.controller..")
                    .should().dependOnClassesThat()
                    .resideInAPackage("com.ems.service..");

    @ArchTest
    static final ArchRule announcementServicesMustNotDependOnControllers =
            noClasses()
                    .that().resideInAPackage("com.ems.announcement.service..")
                    .should().dependOnClassesThat()
                    .resideInAPackage("com.ems.announcement.controller..");

}
