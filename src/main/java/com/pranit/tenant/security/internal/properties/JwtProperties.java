package com.pranit.tenant.security.internal.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Asymmetric RS256 JWT configuration properties.
 */
@ConfigurationProperties(prefix = "security.jwt")
public record JwtProperties(
        String issuer,
        long accessTokenTtlSeconds,
        long refreshTokenTtlSeconds,
        String privateKeyPath,
        String publicKeyPath
) {
}
