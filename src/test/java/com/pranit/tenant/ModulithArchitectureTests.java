package com.pranit.tenant;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

/**
 * Verifies Spring Modulith module boundaries, {@code @NamedInterface("api")} exports,
 * {@code internal} package encapsulation, and acyclic dependencies.
 */
class ModulithArchitectureTests {

    @Test
    void verifiesModularArchitecture() {
        final ApplicationModules modules = ApplicationModules.of(MultiTenantApplication.class);
        modules.verify();
    }
}
