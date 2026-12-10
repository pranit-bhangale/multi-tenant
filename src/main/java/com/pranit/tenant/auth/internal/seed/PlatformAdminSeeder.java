package com.pranit.tenant.auth.internal.seed;

import com.pranit.tenant.identity.api.UserAuthGateway;
import com.pranit.tenant.tenancy.api.TenantContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

/**
 * Seeds the default {@code PLATFORM_ADMIN} user in {@code platform.users} on application startup
 * so platform governance (approving tenants) can log in without a {@code companyCode}.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public final class PlatformAdminSeeder implements CommandLineRunner {

    private final PlatformAdminSeedProperties properties;
    private final UserAuthGateway userAuthGateway;

    @Override
    public void run(final String @NonNull ... args) {
        if (properties.username() == null || properties.username().isBlank()
                || properties.password() == null || properties.password().isBlank()) {
            log.warn("Platform admin seed credentials not configured; skipping default seeding.");
            return;
        }
        TenantContext.runWithTenant(null, TenantContext.PLATFORM_SCHEMA, () ->
                userAuthGateway.ensurePlatformAdminExists(
                        properties.username(),
                        properties.email(),
                        properties.password()
                ));
    }
}
