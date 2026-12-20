package com.ems.architecture;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/** Keeps notification HTTP and application layers inside the notification domain. */
@AnalyzeClasses(
        packages = "com.ems",
        importOptions = ImportOption.DoNotIncludeTests.class
)
class NotificationArchitectureTest {

    @ArchTest
    static final ArchRule notificationControllersMustUseDomainServices =
            noClasses()
                    .that().resideInAPackage("com.ems.notification.controller..")
                    .should().dependOnClassesThat()
                    .resideInAnyPackage(
                            "com.ems.service..",
                            "com.ems.repository..");

    @ArchTest
    static final ArchRule notificationServicesMustNotDependOnControllers =
            noClasses()
                    .that().resideInAPackage("com.ems.notification.service..")
                    .should().dependOnClassesThat()
                    .resideInAPackage("com.ems.notification.controller..");
}
