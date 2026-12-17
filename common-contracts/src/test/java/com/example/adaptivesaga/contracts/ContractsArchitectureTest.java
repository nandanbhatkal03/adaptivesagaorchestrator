package com.example.adaptivesaga.contracts;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;

/** common-contracts is shared by every service, so it must stay free of frameworks (build prompt §4.1). */
class ContractsArchitectureTest {

    private static final JavaClasses CLASSES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("com.example.adaptivesaga.contracts");

    @Test
    void contractsDoNotDependOnSpringJpaOrAmqp() {
        noClasses()
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage(
                        "org.springframework..", "jakarta.persistence..", "org.hibernate..", "com.rabbitmq..")
                .check(CLASSES);
    }

    @Test
    void onlyTheCodecUsesJackson() {
        noClasses()
                .that()
                .resideOutsideOfPackage("..contracts.codec..")
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage("tools.jackson..", "com.fasterxml..")
                .check(CLASSES);
    }

    @Test
    void contractsDoNotDependOnAnyService() {
        noClasses()
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage(
                        "com.example.adaptivesaga.order..",
                        "com.example.adaptivesaga.inventory..",
                        "com.example.adaptivesaga.payment..",
                        "com.example.adaptivesaga.orchestrator..",
                        "com.example.adaptivesaga.gateway..")
                .check(CLASSES);
    }

    @Test
    void messageRecordsDoNotDependOnTheCodec() {
        noClasses()
                .that()
                .resideInAnyPackage("..contracts.command..", "..contracts.event..", "..contracts.dto..")
                .should()
                .dependOnClassesThat()
                .resideInAPackage("..contracts.codec..")
                .check(CLASSES);
    }

    @Test
    void subpackagesOtherThanEnumsAndRootAreFreeOfCycles() {
        // MessageType (enums) maps to command/event records by design; command/event/dto/codec must not cycle.
        slices().matching("com.example.adaptivesaga.contracts.(command|event|dto|codec)..")
                .should()
                .beFreeOfCycles()
                .check(CLASSES);
    }
}
