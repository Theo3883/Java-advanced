package org.vros.architecture;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

/**
 * ArchUnit rules enforcing the modular architecture:
 * <ul>
 *   <li>public module APIs must not depend on implementation details</li>
 *   <li>internal ports must stay interfaces</li>
 *   <li>the shared kernel must not depend on business modules</li>
 *   <li>security must not leak into business modules</li>
 *   <li>the web layer must not depend on infrastructure</li>
 * </ul>
 */
class ArchitectureTest {

    private static final String[] BUSINESS_MODULES = {
            "org.vros.customer..",
            "org.vros.delivery..",
            "org.vros.fleet..",
            "org.vros.identity..",
            "org.vros.optimization..",
            "org.vros.scenario.."
    };

    private static final String[] MODULE_API_PACKAGES = {
            "org.vros.customer.api..",
            "org.vros.delivery.api..",
            "org.vros.fleet.api..",
            "org.vros.identity.api..",
            "org.vros.optimization.api..",
            "org.vros.scenario.api.."
    };

    private static JavaClasses classes;

    @BeforeAll
    static void importClasses() {
        classes = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("org.vros");
    }

    @Test
    void public_module_apis_should_not_depend_on_internal_details() {
        ArchRule rule = noClasses().that().resideInAnyPackage(MODULE_API_PACKAGES)
                .should().dependOnClassesThat().resideInAPackage("..internal..");
        rule.check(classes);
    }

    @Test
    void internal_ports_should_be_interfaces() {
        ArchRule rule = classes().that().resideInAPackage("..internal.port..")
                .should().beInterfaces();
        rule.check(classes);
    }

    @Test
    void shared_kernel_should_not_depend_on_business_modules() {
        ArchRule rule = noClasses().that().resideInAPackage("org.vros.shared..")
                .should().dependOnClassesThat().resideInAnyPackage(BUSINESS_MODULES);
        rule.check(classes);
    }

    @Test
    void business_modules_should_not_depend_on_security() {
        ArchRule rule = noClasses().that().resideInAnyPackage(BUSINESS_MODULES)
                .should().dependOnClassesThat().resideInAnyPackage(
                        "org.springframework.security..",
                        "org.vros.security.."
                );
        rule.check(classes);
    }

    @Test
    void web_layer_should_not_depend_on_infrastructure() {
        ArchRule rule = noClasses().that().resideInAPackage("org.vros.api..")
                .should().dependOnClassesThat().resideInAPackage("org.vros.infrastructure..");
        rule.check(classes);
    }

    @Test
    void business_modules_should_not_depend_on_technical_outer_layers() {
        ArchRule rule = noClasses().that().resideInAnyPackage(BUSINESS_MODULES)
                .should().dependOnClassesThat().resideInAnyPackage(
                        "org.vros.api..",
                        "org.vros.devtools..",
                        "org.vros.infrastructure..",
                        "org.vros.security.."
                );
        rule.check(classes);
    }

    @Test
    void top_level_packages_should_be_free_of_cycles() {
        ArchRule rule = slices().matching("org.vros.(*)..").should().beFreeOfCycles();
        rule.check(classes);
    }
}
