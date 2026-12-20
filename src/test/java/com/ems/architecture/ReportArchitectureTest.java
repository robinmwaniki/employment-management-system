package com.ems.architecture;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/** Keeps the reporting HTTP and application layers separated. */
@AnalyzeClasses(
        packages = "com.ems",
        importOptions = ImportOption.DoNotIncludeTests.class
)
class ReportArchitectureTest {

    @ArchTest
    static final ArchRule reportControllersMustNotDependOnSharedTechnicalServices =
            noClasses()
                    .that().resideInAPackage("com.ems.report.controller..")
                    .should().dependOnClassesThat()
                    .resideInAnyPackage(
                            "com.ems.service..",
                            "com.ems.repository..");

    @ArchTest
    static final ArchRule reportServicesMustNotDependOnControllers =
            noClasses()
                    .that().resideInAPackage("com.ems.report.service..")
                    .should().dependOnClassesThat()
                    .resideInAPackage("com.ems.report.controller..");
}
