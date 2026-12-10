package com.pranit.tenant.auth.internal.seed;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Default credentials for seeding the initial {@code PLATFORM_ADMIN} user inside
 * {@code platform.users}.
 */
@ConfigurationProperties(prefix = "platform.admin")
public record PlatformAdminSeedProperties(
        String username,
        String email,
        String password
) {
}
