package com.example.adaptivesaga.inventory;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;

/** Hexagonal layering rules (build prompt §4.2). Their subject layers have classes since M4, so a rule that matches nothing fails. */
class InventoryArchitectureTest {

    private static final String ROOT = "com.example.adaptivesaga.inventory";

    private static final JavaClasses CLASSES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages(ROOT);

    @Test
    void domainIsFreeOfFrameworks() {
        noClasses()
                .that()
                .resideInAPackage("..inventory.domain..")
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage(
                        "org.springframework..",
                        "jakarta.persistence..",
                        "org.hibernate..",
                        "tools.jackson..",
                        "com.fasterxml..",
                        "com.rabbitmq..")
                .check(CLASSES);
    }

    @Test
    void domainDoesNotDependOnOuterLayers() {
        noClasses()
                .that()
                .resideInAPackage("..inventory.domain..")
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage(
                        "..inventory.application..",
                        "..inventory.api..",
                        "..inventory.messaging..",
                        "..inventory.outbox..",
                        "..inventory.idempotency..",
                        "..inventory.persistence..")
                .check(CLASSES);
    }

    @Test
    void applicationDoesNotDependOnAdapters() {
        noClasses()
                .that()
                .resideInAPackage("..inventory.application..")
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage(
                        "..inventory.api..",
                        "..inventory.messaging..",
                        "..inventory.outbox..",
                        "..inventory.idempotency..",
                        "..inventory.persistence..")
                .check(CLASSES);
    }

    @Test
    void doesNotDependOnOtherServices() {
        noClasses()
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage(
                        "com.example.adaptivesaga.order..",
                        "com.example.adaptivesaga.payment..",
                        "com.example.adaptivesaga.orchestrator..",
                        "com.example.adaptivesaga.gateway..")
                .check(CLASSES);
    }

    @Test
    void packagesAreFreeOfCycles() {
        slices().matching(ROOT + ".(*)..").should().beFreeOfCycles().check(CLASSES);
    }
}
