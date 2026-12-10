package com.pranit.tenant.security.api;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.util.Optional;

/**
 * Public HTTP cookie and Bearer header extraction/attachment contract exposed by {@code security::api}.
 */
public interface TokenCookieService {

    Optional<String> resolveAccessToken(HttpServletRequest request);

    Optional<String> resolveRefreshToken(HttpServletRequest request, String bodyToken);

    void attachTokenCookies(HttpServletResponse response, String accessToken, String refreshToken);

    void clearTokenCookies(HttpServletResponse response);
}
