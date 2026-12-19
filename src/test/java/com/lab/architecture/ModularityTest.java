package com.lab.architecture;

import com.lab.LabApplication;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;
import org.springframework.modulith.docs.Documenter;

/** Module boundaries checked by Spring Modulith (ADR-0003), on top of the ArchitectureTest rules. */
class ModularityTest {

    private static final ApplicationModules MODULES = ApplicationModules.of(LabApplication.class);

    @Test
    void shouldRespectModuleBoundaries() {
        MODULES.verify();
    }

    /** C4 and PlantUML diagrams of the modules, written to target/spring-modulith-docs. */
    @Test
    void shouldWriteModuleDocumentation() {
        new Documenter(MODULES).writeDocumentation();
    }
}
