package com.pranit.tenant.security.internal.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * Explicit CORS configuration properties supporting cross-origin HttpOnly cookie delivery.
 */
@ConfigurationProperties(prefix = "security.cors")
public record CorsProperties(
        List<String> allowedOrigins,
        List<String> allowedMethods,
        List<String> allowedHeaders,
        List<String> exposedHeaders,
        boolean allowCredentials,
        long maxAgeSeconds
) {
    public CorsProperties {
        allowedOrigins = (allowedOrigins == null || allowedOrigins.isEmpty())
                ? List.of("http://localhost:3000") : List.copyOf(allowedOrigins);
        allowedMethods = (allowedMethods == null || allowedMethods.isEmpty())
                ? List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS") : List.copyOf(allowedMethods);
        allowedHeaders = (allowedHeaders == null || allowedHeaders.isEmpty())
                ? List.of("Authorization", "Content-Type", "X-API-Version", "X-Tenant-Id", "X-Company-Code", "X-Requested-With")
                : List.copyOf(allowedHeaders);
        exposedHeaders = (exposedHeaders == null || exposedHeaders.isEmpty())
                ? List.of("Set-Cookie", "X-RateLimit-Limit", "X-RateLimit-Remaining", "Retry-After")
                : List.copyOf(exposedHeaders);
        if (maxAgeSeconds <= 0) {
            maxAgeSeconds = 3600L;
        }
    }
}
