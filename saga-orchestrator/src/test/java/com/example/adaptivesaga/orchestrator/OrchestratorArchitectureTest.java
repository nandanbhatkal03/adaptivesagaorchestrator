package com.example.adaptivesaga.orchestrator;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.example.adaptivesaga.orchestrator.domain.SagaInstance;
import com.example.adaptivesaga.orchestrator.domain.SagaStatus;
import com.example.adaptivesaga.orchestrator.domain.StepExecution;
import com.example.adaptivesaga.orchestrator.domain.StepStatus;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;

/** Layering of the orchestrator (build prompt §4.1–4.3, ADR-0003 rule 1). */
class OrchestratorArchitectureTest {

    private static final String ROOT = "com.example.adaptivesaga.orchestrator";

    private static final JavaClasses CLASSES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages(ROOT);

    private static final String[] FRAMEWORKS = {
        "org.springframework..",
        "jakarta.persistence..",
        "org.hibernate..",
        "tools.jackson..",
        "com.fasterxml..",
        "com.rabbitmq..",
        "org.slf4j.."
    };

    private static final String[] ADAPTERS = {
        "..orchestrator.api..",
        "..orchestrator.messaging..",
        "..orchestrator.outbox..",
        "..orchestrator.inbox..",
        "..orchestrator.persistence..",
        "..orchestrator.scheduler.."
    };

    @Test
    void coreIsPureJava() {
        noClasses()
                .that()
                .resideInAnyPackage(
                        "..orchestrator.domain..",
                        "..orchestrator.state..",
                        "..orchestrator.recoverypolicy..",
                        "..orchestrator.compensation..")
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage(FRAMEWORKS)
                .check(CLASSES);
    }

    @Test
    void engineIsPureJava() {
        noClasses()
                .that()
                .haveSimpleNameStartingWith("OrderSagaEngine")
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage(FRAMEWORKS)
                .check(CLASSES);
    }

    @Test
    void domainDependsOnNothingInTheOrchestrator() {
        noClasses()
                .that()
                .resideInAPackage("..orchestrator.domain..")
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage(
                        "..orchestrator.application..",
                        "..orchestrator.state..",
                        "..orchestrator.recoverypolicy..",
                        "..orchestrator.compensation..")
                .orShould()
                .dependOnClassesThat()
                .resideInAnyPackage(ADAPTERS)
                .check(CLASSES);
    }

    @Test
    void applicationAndPolicyDoNotDependOnAdapters() {
        noClasses()
                .that()
                .resideInAnyPackage(
                        "..orchestrator.application..",
                        "..orchestrator.state..",
                        "..orchestrator.recoverypolicy..",
                        "..orchestrator.compensation..")
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage(ADAPTERS)
                .check(CLASSES);
    }

    @Test
    void onlyTheStateMachineChangesStates() {
        noClasses()
                .that()
                .resideOutsideOfPackage("..orchestrator.state..")
                .should()
                .callMethod(SagaInstance.class, "changeStatus", SagaStatus.class)
                .orShould()
                .callMethod(StepExecution.class, "changeStatus", StepStatus.class)
                .check(CLASSES);
    }

    @Test
    void doesNotDependOnOtherServices() {
        noClasses()
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage(
                        "com.example.adaptivesaga.order..",
                        "com.example.adaptivesaga.inventory..",
                        "com.example.adaptivesaga.payment..",
                        "com.example.adaptivesaga.gateway..")
                .check(CLASSES);
    }

    @Test
    void packagesAreFreeOfCycles() {
        slices().matching(ROOT + ".(*)..").should().beFreeOfCycles().check(CLASSES);
    }
}
