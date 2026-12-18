package com.example.adaptivesaga.gateway;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;

class GatewayArchitectureTest {

    @Test
    void gatewayDependsOnNoServiceCode() {
        noClasses()
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage(
                        "com.example.adaptivesaga.order..",
                        "com.example.adaptivesaga.inventory..",
                        "com.example.adaptivesaga.payment..",
                        "com.example.adaptivesaga.orchestrator..",
                        "com.example.adaptivesaga.contracts..")
                .check(new ClassFileImporter()
                        .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                        .importPackages("com.example.adaptivesaga.gateway"));
    }
}
