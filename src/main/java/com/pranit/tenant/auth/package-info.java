/**
 * Authentication and session module providing user registration (with welcome email),
 * login, pessimistic-locked refresh token family rotation, and dual-token logout
 * built cleanly on top of {@code security::api}.
 */
@ApplicationModule(
        displayName = "Auth",
        allowedDependencies = {"security::api", "identity::api", "tenancy::api", "notification::api", "shared"}
)
package com.pranit.tenant.auth;

import org.springframework.modulith.ApplicationModule;
