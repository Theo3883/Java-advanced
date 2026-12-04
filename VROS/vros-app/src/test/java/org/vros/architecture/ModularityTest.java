package org.vros.architecture;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;
import org.vros.VrosApplication;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies that the application follows its declared module structure. Fails the build if a
 * module reaches into another module's internal packages or uses a dependency it did not declare.
 */
class ModularityTest {

    private static final ApplicationModules MODULES = ApplicationModules.of(VrosApplication.class);

    @Test
    void module_structure_is_valid() {
        MODULES.verify();
    }

    @Test
    void all_business_modules_are_detected() {
        assertThat(MODULES.stream().map(module -> module.getDisplayName()))
                .contains("Customer", "Delivery", "Fleet", "Identity", "Optimization", "Scenario");
    }
}
