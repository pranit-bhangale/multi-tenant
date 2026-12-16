package com.pranit.tenant.auth.application.service;

import com.pranit.tenant.auth.application.dto.AuthTokenResponse;
import com.pranit.tenant.auth.application.dto.LoginRequest;
import com.pranit.tenant.auth.application.dto.RegisterRequest;
import com.pranit.tenant.identity.api.UserSummary;
import org.jspecify.annotations.Nullable;

/**
 * Pure application service contract covering tenant user registration (with welcome email),
 * JWT login, single-use refresh token rotation, and full Redis/PostgreSQL session revocation.
 */
public interface AuthService {

    /**
     * Registers a new {@code USER} inside the target tenant schema and triggers a welcome email
     * asynchronously after transaction commit.
     */
    UserSummary register(RegisterRequest request);

    /**
     * Authenticates credentials inside the target schema and issues a fresh access/refresh token pair.
     */
    IssuedSession login(LoginRequest request);

    /**
     * Rotates a single-use refresh token with pessimistic locking, tenant-active verification,
     * and reuse detection.
     */
    IssuedSession refresh(String rawRefreshToken);

    /**
     * Revokes all active access and refresh tokens for the authenticated user across devices.
     */
    void logout(@Nullable String accessToken, @Nullable String refreshToken);

    /**
     * Immutable authentication result pairing raw JWT strings (for HTTP cookie attachment at the
     * web boundary) with the response DTO metadata.
     */
    record IssuedSession(
            String accessToken,
            String refreshToken,
            AuthTokenResponse metadata
    ) {
    }
}
