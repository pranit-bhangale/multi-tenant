package com.pranit.tenant;

import com.pranit.tenant.identity.api.PermissionName;
import com.pranit.tenant.identity.api.RoleName;
import com.pranit.tenant.identity.api.UserCredentialView;
import com.pranit.tenant.security.api.JwtTokenService;
import com.pranit.tenant.security.api.TokenCookieService;
import com.pranit.tenant.security.api.TokenRevocationService;
import com.pranit.tenant.security.api.UserDetail;
import com.pranit.tenant.security.internal.cookie.CookieTokenServiceImpl;
import com.pranit.tenant.security.internal.filter.JwtAuthenticationFilter;
import com.pranit.tenant.security.internal.jwt.JwtTokenServiceImpl;
import com.pranit.tenant.security.internal.jwt.RsaKeyProvider;
import com.pranit.tenant.security.internal.properties.CookieProperties;
import com.pranit.tenant.security.internal.properties.JwtProperties;
import com.pranit.tenant.shared.api.exception.UnauthorizedAccessException;
import com.pranit.tenant.tenancy.api.TenantContext;
import com.pranit.tenant.tenancy.api.TenantSchemaResolver;
import com.pranit.tenant.tenancy.api.TenantValidationService;
import com.pranit.tenant.tenancy.internal.infrastructure.datasource.TenantAwareDataSource;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.servlet.HandlerExceptionResolver;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Verifies critical multi-tenant security isolation invariants:
 * - {@link JwtAuthenticationFilter} blocks cross-tenant token spoofing when {@link TenantContext} is bound to another tenant.
 * - {@link JwtAuthenticationFilter} restores {@link TenantContext} cleanly on platform-skipped endpoints (e.g. {@code /api/auth/me}).
 * - {@link JwtAuthenticationFilter} skips {@code /api/auth/logout} so expired access cookies don't block logout.
 * - {@link TenantAwareDataSource} proxy unwraps checked {@link SQLException}s without {@code UndeclaredThrowableException}.
 */
class SecurityIsolationTest {

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    void jwtFilterRejectsCrossTenantSpoofing() throws Exception {
        final JwtProperties jwtProps = new JwtProperties("multi-tenant-test", 900, 86400, "", "");
        final JwtTokenService jwtService = new JwtTokenServiceImpl(jwtProps, new RsaKeyProvider(jwtProps));
        final TokenCookieService cookieService = new CookieTokenServiceImpl(
                new CookieProperties("accessToken", "refreshToken", true, false, "Lax"), jwtProps);
        final TokenRevocationService revocationService = mock(TokenRevocationService.class);
        final TenantSchemaResolver schemaResolver = mock(TenantSchemaResolver.class);
        final TenantValidationService validationService = mock(TenantValidationService.class);
        final HandlerExceptionResolver exceptionResolver = mock(HandlerExceptionResolver.class);
        final FilterChain filterChain = mock(FilterChain.class);

        final UUID tenantA = UUID.randomUUID();
        final UUID tenantB = UUID.randomUUID();
        when(validationService.isTenantActive(tenantB)).thenReturn(true);

        final UserDetail tenantBAdmin = UserDetail.from(
                UserCredentialView.builder()
                        .id(UUID.randomUUID())
                        .username("beta_admin")
                        .email("beta@beta.com")
                        .passwordHash("encoded")
                        .roles(Set.of(RoleName.TENANT_ADMIN))
                        .permissions(Set.of(PermissionName.USER_READ))
                        .enabled(true)
                        .deleted(false)
                        .build(),
                tenantB,
                "tenant_beta"
        );
        final String tenantBJwt = jwtService.issueAccessToken(tenantBAdmin);

        // Simulate TenantResolutionFilter binding Tenant A from X-Tenant-Id header
        TenantContext.setCurrentTenant(tenantA);
        TenantContext.setCurrentSchema("tenant_acme");

        final JwtAuthenticationFilter filter = new JwtAuthenticationFilter(
                cookieService, jwtService, revocationService, schemaResolver, validationService, exceptionResolver);

        final MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/users");
        req.setCookies(new Cookie("accessToken", tenantBJwt));
        final MockHttpServletResponse res = new MockHttpServletResponse();

        filter.doFilter(req, res, filterChain);

        verify(filterChain, never()).doFilter(any(), any());
        final ArgumentCaptor<Exception> exCaptor = ArgumentCaptor.forClass(Exception.class);
        verify(exceptionResolver).resolveException(eq(req), eq(res), isNull(), exCaptor.capture());
        assertThat(exCaptor.getValue())
                .isInstanceOf(UnauthorizedAccessException.class)
                .hasMessageContaining("does not match");
    }

    @Test
    void jwtFilterRestoresTenantContextOnAuthMeAndSkipsLogout() throws Exception {
        final JwtProperties jwtProps = new JwtProperties("multi-tenant-test", 900, 86400, "", "");
        final JwtTokenService jwtService = new JwtTokenServiceImpl(jwtProps, new RsaKeyProvider(jwtProps));
        final TokenCookieService cookieService = new CookieTokenServiceImpl(
                new CookieProperties("accessToken", "refreshToken", true, false, "Lax"), jwtProps);
        final TokenRevocationService revocationService = mock(TokenRevocationService.class);
        final TenantSchemaResolver schemaResolver = mock(TenantSchemaResolver.class);
        final TenantValidationService validationService = mock(TenantValidationService.class);
        final HandlerExceptionResolver exceptionResolver = mock(HandlerExceptionResolver.class);

        final UUID tenantA = UUID.randomUUID();
        when(validationService.isTenantActive(tenantA)).thenReturn(true);

        final UserDetail user = UserDetail.from(
                UserCredentialView.builder()
                        .id(UUID.randomUUID())
                        .username("alice")
                        .email("alice@acme.com")
                        .passwordHash("encoded")
                        .roles(Set.of(RoleName.USER))
                        .permissions(Set.of(PermissionName.USER_READ))
                        .enabled(true)
                        .deleted(false)
                        .build(),
                tenantA,
                "tenant_acme"
        );
        final String jwt = jwtService.issueAccessToken(user);

        final JwtAuthenticationFilter filter = new JwtAuthenticationFilter(
                cookieService, jwtService, revocationService, schemaResolver, validationService, exceptionResolver);

        final MockHttpServletRequest meReq = new MockHttpServletRequest("GET", "/api/auth/me");
        meReq.setCookies(new Cookie("accessToken", jwt));
        final MockHttpServletResponse meRes = new MockHttpServletResponse();
        final FilterChain meChain = (_, _) -> assertThat(TenantContext.getCurrentTenant()).isEqualTo(tenantA);

        filter.doFilter(meReq, meRes, meChain);
        assertThat(TenantContext.getCurrentTenant()).isNull();
        assertThat(TenantContext.getCurrentSchema()).isNull();

        final MockHttpServletRequest logoutReq = new MockHttpServletRequest("POST", "/api/auth/logout");
        final FilterChain logoutChain = mock(FilterChain.class);
        filter.doFilter(logoutReq, new MockHttpServletResponse(), logoutChain);
        verify(logoutChain).doFilter(eq(logoutReq), any());
    }

    @Test
    void tenantAwareDataSourceUnwrapsCheckedSqlException() throws Exception {
        final DataSource delegate = mock(DataSource.class);
        final Connection physical = mock(Connection.class);
        final Statement stmt = mock(Statement.class);

        when(delegate.getConnection()).thenReturn(physical);
        when(physical.createStatement()).thenReturn(stmt);
        when(physical.prepareStatement("SELECT 1")).thenThrow(new SQLException("boom", "42000"));

        final TenantAwareDataSource ds = new TenantAwareDataSource(delegate);
        try (Connection conn = ds.getConnection()) {
            assertThatThrownBy(() -> conn.prepareStatement("SELECT 1"))
                    .isInstanceOf(SQLException.class)
                    .hasMessage("boom");
        }
    }
}
