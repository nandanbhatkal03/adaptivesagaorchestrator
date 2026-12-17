package com.example.adaptivesaga.payment;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;

/**
 * Hexagonal layering rules (build prompt §4.2). {@code allowEmptyShould(true)} is needed only while the
 * packages hold no classes yet (M3); remove it in M4 (tracked in docs/tech-debt.md).
 */
class PaymentArchitectureTest {

    private static final String ROOT = "com.example.adaptivesaga.payment";

    private static final JavaClasses CLASSES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages(ROOT);

    @Test
    void domainIsFreeOfFrameworks() {
        noClasses()
                .that()
                .resideInAPackage("..payment.domain..")
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage(
                        "org.springframework..",
                        "jakarta.persistence..",
                        "org.hibernate..",
                        "tools.jackson..",
                        "com.fasterxml..",
                        "com.rabbitmq..")
                .allowEmptyShould(true)
                .check(CLASSES);
    }

    @Test
    void domainDoesNotDependOnOuterLayers() {
        noClasses()
                .that()
                .resideInAPackage("..payment.domain..")
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage(
                        "..payment.application..",
                        "..payment.api..",
                        "..payment.messaging..",
                        "..payment.outbox..",
                        "..payment.idempotency..",
                        "..payment.persistence..")
                .allowEmptyShould(true)
                .check(CLASSES);
    }

    @Test
    void applicationDoesNotDependOnAdapters() {
        noClasses()
                .that()
                .resideInAPackage("..payment.application..")
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage(
                        "..payment.api..",
                        "..payment.messaging..",
                        "..payment.outbox..",
                        "..payment.idempotency..",
                        "..payment.persistence..")
                .allowEmptyShould(true)
                .check(CLASSES);
    }

    @Test
    void doesNotDependOnOtherServices() {
        noClasses()
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage(
                        "com.example.adaptivesaga.inventory..",
                        "com.example.adaptivesaga.order..",
                        "com.example.adaptivesaga.orchestrator..",
                        "com.example.adaptivesaga.gateway..")
                .check(CLASSES);
    }

    @Test
    void packagesAreFreeOfCycles() {
        slices().matching(ROOT + ".(*)..")
                .should()
                .beFreeOfCycles()
                .allowEmptyShould(true)
                .check(CLASSES);
    }
}
