/**
 * Multi-tenancy module managing tenant onboarding, PostgreSQL schema provisioning,
 * request/async tenant context propagation, Hibernate/jOOQ isolation, and SSE lifecycle streaming.
 */
@ApplicationModule(
        displayName = "Tenancy",
        allowedDependencies = {"shared", "notification::api"}
)
package com.pranit.tenant.tenancy;

import org.springframework.modulith.ApplicationModule;
