package com.lab.architecture;

import com.lab.LabApplication;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;
import org.springframework.modulith.docs.Documenter;

/** Frontières des modules vérifiées par Spring Modulith (ADR-0003), en plus des règles d'ArchitectureTest. */
class ModularityTest {

    private static final ApplicationModules MODULES = ApplicationModules.of(LabApplication.class);

    @Test
    void shouldRespectModuleBoundaries() {
        MODULES.verify();
    }

    /** Diagrammes C4 et PlantUML des modules, écrits dans target/spring-modulith-docs. */
    @Test
    void shouldWriteModuleDocumentation() {
        new Documenter(MODULES).writeDocumentation();
    }
}
