package com.pranit.tenant.security.internal.cookie;

import com.pranit.tenant.security.api.TokenCookieService;
import com.pranit.tenant.security.internal.properties.CookieProperties;
import com.pranit.tenant.security.internal.properties.JwtProperties;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Arrays;
import java.util.Optional;

/**
 * {@link TokenCookieService} implementation reading Bearer headers / HttpOnly cookies
 * and writing/clearing HttpOnly cookies with {@code Cache-Control: no-store}.
 */
@Service
@RequiredArgsConstructor
public final class CookieTokenServiceImpl implements TokenCookieService {

    private static final String BEARER_PREFIX = "Bearer ";

    private final CookieProperties cookieProperties;
    private final JwtProperties jwtProperties;

    @Override
    public Optional<String> resolveAccessToken(final HttpServletRequest request) {
        final String authHeader = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authHeader != null && authHeader.startsWith(BEARER_PREFIX)) {
            final String token = authHeader.substring(BEARER_PREFIX.length()).trim();
            if (!token.isBlank()) {
                return Optional.of(token);
            }
        }
        return readCookie(request, cookieProperties.accessTokenName());
    }

    @Override
    public Optional<String> resolveRefreshToken(final HttpServletRequest request, final String bodyToken) {
        if (bodyToken != null && !bodyToken.isBlank()) {
            return Optional.of(bodyToken.trim());
        }
        return readCookie(request, cookieProperties.refreshTokenName());
    }

    @Override
    public void attachTokenCookies(
            final HttpServletResponse response,
            final String accessToken,
            final String refreshToken
    ) {
        final ResponseCookie accessCookie = buildCookie(
                cookieProperties.accessTokenName(),
                accessToken,
                Duration.ofSeconds(jwtProperties.accessTokenTtlSeconds())
        );
        final ResponseCookie refreshCookie = buildCookie(
                cookieProperties.refreshTokenName(),
                refreshToken,
                Duration.ofSeconds(jwtProperties.refreshTokenTtlSeconds())
        );
        response.addHeader(HttpHeaders.SET_COOKIE, accessCookie.toString());
        response.addHeader(HttpHeaders.SET_COOKIE, refreshCookie.toString());
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
    }

    @Override
    public void clearTokenCookies(final HttpServletResponse response) {
        response.addHeader(HttpHeaders.SET_COOKIE,
                buildCookie(cookieProperties.accessTokenName(), "", Duration.ZERO).toString());
        response.addHeader(HttpHeaders.SET_COOKIE,
                buildCookie(cookieProperties.refreshTokenName(), "", Duration.ZERO).toString());
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
    }

    private Optional<String> readCookie(final HttpServletRequest request, final String name) {
        final Cookie[] cookies = request.getCookies();
        if (cookies == null || cookies.length == 0) {
            return Optional.empty();
        }
        return Arrays.stream(cookies)
                .filter(c -> name.equals(c.getName()))
                .map(Cookie::getValue)
                .filter(v -> v != null && !v.isBlank())
                .findFirst();
    }

    private ResponseCookie buildCookie(
            final String name,
            final String value,
            final Duration maxAge
    ) {
        return ResponseCookie.from(name, value)
                .httpOnly(cookieProperties.httpOnly())
                .secure(cookieProperties.secure())
                .sameSite(cookieProperties.sameSite())
                .path("/")
                .maxAge(maxAge)
                .build();
    }
}
