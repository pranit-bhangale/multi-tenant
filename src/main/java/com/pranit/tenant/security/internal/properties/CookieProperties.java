package com.pranit.tenant.security.internal.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * HttpOnly cookie configuration for access and refresh tokens.
 */
@ConfigurationProperties(prefix = "security.cookie")
public record CookieProperties(
        String accessTokenName,
        String refreshTokenName,
        boolean httpOnly,
        boolean secure,
        String sameSite
) {
}
