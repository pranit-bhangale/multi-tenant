/**
 * Segregated Security module encapsulating RSA key management, RS256 JWT issuance/parsing,
 * Redis-backed token revocation, HttpOnly cookie handling, Spring Security filter chain,
 * and {@link org.springframework.security.core.userdetails.UserDetailsService}.
 *
 * <p>Only {@code security::api} contracts and {@code UserDetail} are exported to other modules.</p>
 */
@ApplicationModule(
        displayName = "Security",
        allowedDependencies = {"identity::api", "tenancy::api", "shared"}
)
package com.pranit.tenant.security;

import org.springframework.modulith.ApplicationModule;
