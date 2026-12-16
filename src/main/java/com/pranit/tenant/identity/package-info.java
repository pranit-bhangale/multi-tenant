/**
 * Tenant-scoped Identity and RBAC module managing users, constant roles, role-bound permissions,
 * initial admin migration upon tenant approval, and jOOQ-powered RBAC analytics.
 */
@ApplicationModule(
        displayName = "Identity",
        allowedDependencies = {"tenancy::api", "shared"}
)
package com.pranit.tenant.identity;

import org.springframework.modulith.ApplicationModule;
