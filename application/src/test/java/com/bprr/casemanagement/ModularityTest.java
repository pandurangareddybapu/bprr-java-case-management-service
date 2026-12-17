package com.bprr.casemanagement;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;
import org.springframework.modulith.docs.Documenter;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the module boundaries: no dependency cycles between modules, and modules only use
 * each other's public API (named interfaces). Fails the build on a violation.
 * <p>
 * All code is covered: every class lives in a business module, the shared kernel or the
 * application's {@code platform} package.
 */
class ModularityTest {

    static final ApplicationModules MODULES = ApplicationModules.of(CaseManagementApplication.class);

    @Test
    void moduleBoundariesAreRespected() {
        MODULES.verify();
    }

    @Test
    void allPlannedModulesExist() {
        assertThat(MODULES.stream().map(module -> module.getIdentifier().toString()))
                .contains("shared", "platform", "cases", "sla", "notifications", "documents", "admin");
    }

    /**
     * Writes the module diagrams (C4 / PlantUML) and module canvases to
     * {@code application/target/spring-modulith-docs}. With {@code UPDATE_MODULE_DOCS=true} it also
     * refreshes the committed copy in {@code docs/modules}.
     */
    @Test
    void writesModuleDocumentation() {
        new Documenter(MODULES).writeDocumentation();
        if ("true".equalsIgnoreCase(System.getenv("UPDATE_MODULE_DOCS"))) {
            new Documenter(MODULES, Documenter.Options.defaults().withOutputFolder("../docs/modules"))
                    .writeDocumentation();
        }
    }
}
