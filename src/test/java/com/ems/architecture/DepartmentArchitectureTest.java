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
                    .resideInAPackage("com.ems.department.repository..");

    @ArchTest
    static final ArchRule departmentServicesMustNotDependOnControllers =
            noClasses()
                    .that().resideInAPackage("com.ems.department.service..")
                    .should().dependOnClassesThat()
                    .resideInAPackage("com.ems.department.controller..");

    @ArchTest
    static final ArchRule departmentMappersMustNotDependOnApplicationServices =
            noClasses()
                    .that().resideInAPackage("com.ems.department.mapper..")
                    .should().dependOnClassesThat()
                    .resideInAnyPackage(
                            "com.ems.department.service..",
                            "com.ems.department.repository..",
                            "com.ems.department.controller..");

    @ArchTest
    static final ArchRule employeeControllersMustNotAccessRepositories =
            noClasses()
                    .that().resideInAPackage("com.ems.employee.controller..")
                    .should().dependOnClassesThat()
                    .resideInAPackage("com.ems.repository..");


    @ArchTest
    static final ArchRule departmentControllersMustNotAccessSharedRepositories =
            noClasses()
                    .that().resideInAPackage("com.ems.department.controller..")
                    .should().dependOnClassesThat()
                    .resideInAnyPackage(
                            "com.ems.department.repository..",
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
    static final ArchRule employeeServicesMustNotDependOnControllers =
            noClasses()
                    .that().resideInAPackage("com.ems.employee.service..")
                    .should().dependOnClassesThat()
                    .resideInAPackage("com.ems.employee.controller..");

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
    static final ArchRule employeeMappersMustNotDependOnApplicationServices =
            noClasses()
                    .that().resideInAPackage("com.ems.employee.mapper..")
                    .should().dependOnClassesThat()
                    .resideInAnyPackage(
                            "com.ems.employee.service..",
                            "com.ems.employee.repository..",
                            "com.ems.employee.controller..");
}
