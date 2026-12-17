package com.bprr.casemanagement;

import com.tngtech.archunit.core.domain.JavaClass;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;
import org.springframework.modulith.docs.Documenter;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the module boundaries: no dependency cycles between modules, and modules only use
 * each other's public API (named interfaces). Fails the build on a violation.
 * <p>
 * Migration in progress: code that has not yet been moved into its module still lives in the
 * application's old layered packages listed in {@link #NOT_YET_MIGRATED}. Those packages are
 * left out of the check. Each migration step moves code into its module and deletes its
 * package from this list, until the list is empty.
 */
class ModularityTest {

    static final List<String> NOT_YET_MIGRATED = List.of(
            "controller", "document", "domain", "dto", "escalation", "event", "exception",
            "mapper", "notification", "observability", "report", "repository", "service", "workflow");

    static final ApplicationModules MODULES = ApplicationModules.of(CaseManagementApplication.class,
            JavaClass.Predicates.resideInAnyPackage(NOT_YET_MIGRATED.stream()
                    .map(pkg -> "com.bprr.casemanagement." + pkg + "..")
                    .toArray(String[]::new)));

    @Test
    void moduleBoundariesAreRespected() {
        MODULES.verify();
    }

    @Test
    void allPlannedModulesExist() {
        assertThat(MODULES.stream().map(module -> module.getIdentifier().toString()))
                .contains("shared", "platform", "cases", "sla", "notifications", "documents", "admin");
    }

    @Test
    void writeModuleDocumentation() {
        // Writes PlantUML/C4 diagrams and module canvases to target/spring-modulith-docs
        new Documenter(MODULES).writeDocumentation();
    }
}
