package com.pranit.tenant.auth.controller;

import com.pranit.tenant.auth.application.dto.AuthTokenResponse;
import com.pranit.tenant.auth.application.dto.LoginRequest;
import com.pranit.tenant.auth.application.dto.RefreshTokenRequest;
import com.pranit.tenant.auth.application.dto.RegisterRequest;
import com.pranit.tenant.auth.application.service.AuthService;
import com.pranit.tenant.identity.api.UserSummary;
import com.pranit.tenant.security.api.SecurityContextHelper;
import com.pranit.tenant.security.api.UserDetail;
import com.pranit.tenant.shared.api.dto.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Versioned ({@code X-API-Version: v1}) authentication controller providing user registration
 * (with welcome email), JWT login, single-use refresh token rotation, and dual-token logout.
 */
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
@Tag(name = "Authentication", description = "JWT login, registration + welcome email, refresh rotation, and logout")
public final class AuthController {

    private final AuthService authService;

    @Operation(summary = "Register a new tenant user (sends welcome email)")
    @PostMapping(value = "/register", version = "v1")
    public ResponseEntity<ApiResponse<UserSummary>> register(
            @Valid @RequestBody final RegisterRequest request
    ) {
        final UserSummary created = authService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(created, "User registered and welcome email queued."));
    }

    @Operation(summary = "Login with companyCode, username, and password")
    @PostMapping(value = "/login", version = "v1")
    public ResponseEntity<ApiResponse<AuthTokenResponse>> login(
            @Valid @RequestBody final LoginRequest request,
            final HttpServletResponse response
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                authService.login(request, response), "Authenticated successfully."));
    }

    @Operation(summary = "Rotate refresh token and issue new access token")
    @PostMapping(value = "/refresh", version = "v1")
    public ResponseEntity<ApiResponse<AuthTokenResponse>> refresh(
            @RequestBody(required = false) final RefreshTokenRequest body,
            final HttpServletRequest request,
            final HttpServletResponse response
    ) {
        final String bodyToken = body != null ? body.refreshToken() : null;
        return ResponseEntity.ok(ApiResponse.ok(
                authService.refresh(bodyToken, request, response), "Tokens rotated successfully."));
    }

    @Operation(summary = "Logout and revoke both access and refresh tokens")
    @PostMapping(value = "/logout", version = "v1")
    public ResponseEntity<Void> logout(
            @RequestBody(required = false) final RefreshTokenRequest body,
            final HttpServletRequest request,
            final HttpServletResponse response
    ) {
        final String bodyToken = body != null ? body.refreshToken() : null;
        authService.logout(bodyToken, request, response);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Get current authenticated UserDetail principal")
    @GetMapping(value = "/me", version = "v1")
    public ResponseEntity<ApiResponse<UserDetail>> me() {
        return ResponseEntity.ok(
                ApiResponse.ok(SecurityContextHelper.getCurrentUser(), "Authenticated user resolved.")
        );
    }
}
