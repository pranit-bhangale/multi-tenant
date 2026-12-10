package com.pranit.tenant.auth.application.service;

import com.pranit.tenant.auth.application.dto.AuthTokenResponse;
import com.pranit.tenant.auth.application.dto.LoginRequest;
import com.pranit.tenant.auth.application.dto.RegisterRequest;
import com.pranit.tenant.identity.api.UserSummary;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Authentication service contract covering tenant user registration (with welcome email),
 * JWT login, single-use refresh token rotation, and dual-token Redis/PostgreSQL logout.
 */
public interface AuthService {

    /**
     * Registers a new {@code USER} inside the target tenant schema and triggers a welcome email
     * asynchronously after transaction commit.
     */
    UserSummary register(RegisterRequest request);

    /**
     * Authenticates credentials inside the tenant schema and issues a fresh access/refresh token pair.
     */
    AuthTokenResponse login(LoginRequest request, HttpServletResponse response);

    /**
     * Rotates a single-use refresh token with pessimistic locking and reuse detection.
     */
    AuthTokenResponse refresh(String rawRefreshToken, HttpServletRequest request, HttpServletResponse response);

    /**
     * Revokes both the active access token and refresh token and clears auth cookies.
     */
    void logout(String bodyRefreshToken, HttpServletRequest request, HttpServletResponse response);
}
