package com.ems.architecture;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * Enforces the initial Department domain boundaries while the modular-monolith
 * migration is performed incrementally.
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
                    .resideInAnyPackage(
                            "com.ems.employee.repository..",
                            "com.ems.repository..");
}
