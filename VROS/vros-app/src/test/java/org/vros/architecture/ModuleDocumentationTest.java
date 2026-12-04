package org.vros.architecture;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;
import org.springframework.modulith.docs.Documenter;
import org.vros.VrosApplication;

/**
 * Generates the module overview, per-module PlantUML diagrams and module canvases into
 * {@code docs/modulith} so the architecture documentation stays in sync with the code.
 */
class ModuleDocumentationTest {

    @Test
    void writes_module_documentation() {
        ApplicationModules modules = ApplicationModules.of(VrosApplication.class);

        new Documenter(modules, Documenter.Options.defaults()
                .withOutputFolder("../docs/modulith"))
                .writeDocumentation()
                .writeModulesAsPlantUml()
                .writeIndividualModulesAsPlantUml()
                .writeModuleCanvases();
    }
}
