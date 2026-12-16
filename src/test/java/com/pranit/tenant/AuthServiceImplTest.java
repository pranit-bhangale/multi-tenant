package com.pranit.tenant;

import com.pranit.tenant.auth.application.dto.LoginRequest;
import com.pranit.tenant.auth.application.dto.RegisterRequest;
import com.pranit.tenant.auth.application.service.AuthService.IssuedSession;
import com.pranit.tenant.auth.application.service.impl.AuthServiceImpl;
import com.pranit.tenant.auth.controller.AuthController;
import com.pranit.tenant.auth.internal.domain.entity.RefreshToken;
import com.pranit.tenant.auth.internal.repository.RefreshTokenJpaRepository;
import com.pranit.tenant.identity.api.PermissionName;
import com.pranit.tenant.identity.api.RoleName;
import com.pranit.tenant.identity.api.UserAuthGateway;
import com.pranit.tenant.identity.api.UserCredentialView;
import com.pranit.tenant.identity.api.UserSummary;
import com.pranit.tenant.notification.api.EmailPurpose;
import com.pranit.tenant.notification.api.EmailRouter;
import com.pranit.tenant.notification.api.UserWelcomeEvent;
import com.pranit.tenant.security.api.JwtTokenService;
import com.pranit.tenant.security.api.ParsedToken;
import com.pranit.tenant.security.api.TokenCookieService;
import com.pranit.tenant.security.api.TokenRevocationService;
import com.pranit.tenant.security.api.UserDetail;
import com.pranit.tenant.security.api.UserDetailService;
import com.pranit.tenant.security.internal.cookie.CookieTokenServiceImpl;
import com.pranit.tenant.security.internal.jwt.JwtTokenServiceImpl;
import com.pranit.tenant.security.internal.jwt.RsaKeyProvider;
import com.pranit.tenant.security.internal.properties.CookieProperties;
import com.pranit.tenant.security.internal.properties.JwtProperties;
import com.pranit.tenant.security.internal.redis.RedisTokenRevocationStore;
import com.pranit.tenant.shared.api.exception.InvalidTenantStateException;
import com.pranit.tenant.shared.api.exception.TokenExpiredDomainException;
import com.pranit.tenant.shared.api.exception.TokenReuseDetectedException;
import com.pranit.tenant.tenancy.api.TenantContext;
import com.pranit.tenant.tenancy.api.TenantSchemaResolver;
import com.pranit.tenant.tenancy.api.TenantSchemaResolver.ResolvedTenant;
import com.pranit.tenant.tenancy.api.TenantValidationService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Unit tests verifying:
 * - Platform Admin login without {@code companyCode}
 * - Tenant login/registration/refresh rejecting non-active tenants
 * - Cookie-only JWT delivery via {@link AuthController}, single-use refresh rotation, reuse detection
 * - Dual access+refresh Redis/DB logout revocation on virtual threads
 * - Millisecond-precision {@code iat_ms} revocation cutoff preventing same-second false positives
 * - {@code USER_WELCOME} email dispatch via {@link EmailRouter} on registration
 */
class AuthServiceImplTest {

    private final TenantSchemaResolver tenantSchemaResolver = mock(TenantSchemaResolver.class);
    private final TenantValidationService tenantValidationService = mock(TenantValidationService.class);
    private final UserAuthGateway userAuthGateway = mock(UserAuthGateway.class);
    private final AuthenticationManager authenticationManager = mock(AuthenticationManager.class);
    private final UserDetailService userDetailService = mock(UserDetailService.class);
    private final RefreshTokenJpaRepository refreshTokenRepository = mock(RefreshTokenJpaRepository.class);
    private final StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
    @SuppressWarnings("unchecked")
    private final ValueOperations<String, String> valueOps = mock(ValueOperations.class);
    private final EmailRouter emailRouter = mock(EmailRouter.class);
    private final PlatformTransactionManager txManager = mock(PlatformTransactionManager.class);

    private JwtProperties jwtProperties;
    private JwtTokenService jwtTokenService;
    private TokenRevocationService revocationService;
    private TokenCookieService cookieService;
    private AuthServiceImpl authService;
    private AuthController authController;

    private final UUID tenantId = UUID.randomUUID();
    private final UUID userId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        when(txManager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        when(tenantSchemaResolver.resolveByCompanyCode("acme"))
                .thenReturn(new ResolvedTenant(tenantId, "acme", "tenant_acme", "ACTIVE", true));
        when(tenantSchemaResolver.resolveByCompanyCode("pending_co"))
                .thenReturn(new ResolvedTenant(UUID.randomUUID(), "pending_co", "tenant_pending_co", "PENDING", false));
        when(tenantSchemaResolver.resolveByCompanyCode("approved_co"))
                .thenReturn(new ResolvedTenant(UUID.randomUUID(), "approved_co", "tenant_approved_co", "APPROVED", false));
        when(tenantSchemaResolver.resolveTenantSchema(tenantId)).thenReturn("tenant_acme");
        when(tenantValidationService.isTenantActive(tenantId)).thenReturn(true);
        when(emailRouter.buildLoginLink("acme")).thenReturn("http://localhost:3000/login?companyCode=acme");

        jwtProperties = new JwtProperties("multi-tenant-test", 900, 86400, "", "");
        final CookieProperties cookieProperties = new CookieProperties("accessToken", "refreshToken", true, false, "Lax");
        final RsaKeyProvider keyProvider = new RsaKeyProvider(jwtProperties);
        jwtTokenService = new JwtTokenServiceImpl(jwtProperties, keyProvider);
        revocationService = new RedisTokenRevocationStore(redisTemplate, jwtProperties);
        cookieService = new CookieTokenServiceImpl(cookieProperties, jwtProperties);

        authService = new AuthServiceImpl(
                tenantSchemaResolver,
                tenantValidationService,
                userAuthGateway,
                authenticationManager,
                userDetailService,
                jwtTokenService,
                revocationService,
                refreshTokenRepository,
                emailRouter,
                Executors.newVirtualThreadPerTaskExecutor(),
                txManager
        );
        authController = new AuthController(authService, cookieService);
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    void platformAdminCanLoginWithoutCompanyCode() {
        final UserDetail platformAdmin = UserDetail.from(
                UserCredentialView.builder()
                        .id(userId)
                        .username("platform_admin")
                        .email("platform-admin@multi-tenant.local")
                        .passwordHash("encoded")
                        .enabled(true)
                        .deleted(false)
                        .roles(Set.of(RoleName.PLATFORM_ADMIN))
                        .permissions(Set.of(PermissionName.TENANT_APPROVE))
                        .build(),
                null,
                TenantContext.PLATFORM_SCHEMA
        );

        when(authenticationManager.authenticate(any()))
                .thenReturn(UsernamePasswordAuthenticationToken.authenticated(
                        platformAdmin, null, platformAdmin.getAuthorities()));
        when(refreshTokenRepository.save(any(RefreshToken.class))).thenAnswer(inv -> inv.getArgument(0));

        final MockHttpServletResponse response = new MockHttpServletResponse();
        final var body = authController.login(LoginRequest.builder()
                .companyCode(null)
                .username("platform_admin")
                .password("PlatformAdmin@123")
                .build(), response).getBody();

        assertThat(body).isNotNull();
        final var metadata = body.data();
        assertThat(metadata.tenantId()).isNull();
        assertThat(metadata.schemaName()).isEqualTo(TenantContext.PLATFORM_SCHEMA);
        assertThat(metadata.roles()).containsExactly(RoleName.PLATFORM_ADMIN);
        assertThat(response.getCookie("accessToken")).isNotNull();
        assertThat(response.getCookie("refreshToken")).isNotNull();
    }

    @Test
    void registerValidatesActiveTenantAndSendsUserWelcomeEmail() {
        when(userAuthGateway.registerStandardUser("alice", "alice@acme.com", "SecretPass123"))
                .thenReturn(UserSummary.builder()
                        .id(userId)
                        .username("alice")
                        .email("alice@acme.com")
                        .enabled(true)
                        .deleted(false)
                        .roles(Set.of(RoleName.USER))
                        .build());

        final UserSummary created = authService.register(RegisterRequest.builder()
                .companyCode("acme")
                .username("alice")
                .email("alice@acme.com")
                .password("SecretPass123")
                .build());

        assertThat(created.username()).isEqualTo("alice");
        verify(emailRouter).send(
                UserWelcomeEvent.builder()
                        .email("alice@acme.com")
                        .username("alice")
                        .companyCode("acme")
                        .loginLink("http://localhost:3000/login?companyCode=acme")
                        .build(),
                EmailPurpose.USER_WELCOME
        );
    }

    @Test
    void rejectsRegistrationAndLoginUntilManuallyActivated() {
        assertThatThrownBy(() -> authService.register(RegisterRequest.builder()
                .companyCode("pending_co")
                .username("bob")
                .email("bob@pending.com")
                .password("SecretPass123")
                .build()))
                .isInstanceOf(InvalidTenantStateException.class);

        assertThatThrownBy(() -> authService.login(LoginRequest.builder()
                .companyCode("approved_co")
                .username("bob")
                .password("SecretPass123")
                .build()))
                .isInstanceOf(InvalidTenantStateException.class)
                .hasMessageContaining("APPROVED");
    }

    @Test
    void loginRotatesAndLogoutRevokesBothAccessAndRefreshTokensInCookies() {
        final UserDetail userDetail = UserDetail.from(
                UserCredentialView.builder()
                        .id(userId)
                        .username("alice")
                        .email("alice@acme.com")
                        .passwordHash("encoded")
                        .enabled(true)
                        .deleted(false)
                        .roles(Set.of(RoleName.USER))
                        .permissions(Set.of(PermissionName.USER_READ))
                        .build(),
                tenantId,
                "tenant_acme"
        );

        when(authenticationManager.authenticate(any()))
                .thenReturn(UsernamePasswordAuthenticationToken.authenticated(
                        userDetail, null, userDetail.getAuthorities()));
        when(userDetailService.loadUserById(userId)).thenReturn(userDetail);
        when(refreshTokenRepository.save(any(RefreshToken.class))).thenAnswer(inv -> inv.getArgument(0));

        final MockHttpServletResponse loginResponse = new MockHttpServletResponse();
        final var issued = authController.login(LoginRequest.builder()
                .companyCode("acme")
                .username("alice")
                .password("SecretPass123")
                .build(), loginResponse).getBody().data();

        assertThat(issued.username()).isEqualTo("alice");
        verifyNoInteractions(emailRouter);

        final Cookie loginAccessCookie = loginResponse.getCookie("accessToken");
        final Cookie loginRefreshCookie = loginResponse.getCookie("refreshToken");
        assertThat(loginAccessCookie).isNotNull();
        assertThat(loginRefreshCookie).isNotNull();
        assertThat(loginResponse.getHeader(HttpHeaders.CACHE_CONTROL)).isEqualTo("no-store");

        final ParsedToken refreshParsed = jwtTokenService.parseAndValidate(loginRefreshCookie.getValue());
        final String oldJti = refreshParsed.jti();

        final RefreshToken storedToken = RefreshToken.builder()
                .id(UUID.randomUUID())
                .jti(oldJti)
                .userId(userId)
                .expiresAt(Instant.now().plusSeconds(3600))
                .revoked(false)
                .build();
        when(refreshTokenRepository.findByJtiForUpdate(oldJti)).thenReturn(Optional.of(storedToken));

        final MockHttpServletRequest refreshReq = new MockHttpServletRequest();
        refreshReq.setCookies(loginRefreshCookie);
        final MockHttpServletResponse refreshResponse = new MockHttpServletResponse();
        authController.refresh(null, refreshReq, refreshResponse);

        assertThat(storedToken.isRevoked()).isTrue();
        assertThat(storedToken.getReplacedByJti()).isNotBlank();

        final Cookie rotatedAccessCookie = refreshResponse.getCookie("accessToken");
        final Cookie rotatedRefreshCookie = refreshResponse.getCookie("refreshToken");
        assertThat(rotatedAccessCookie).isNotNull();
        assertThat(rotatedRefreshCookie).isNotNull();

        final ParsedToken newAccessParsed = jwtTokenService.parseAndValidate(rotatedAccessCookie.getValue());
        final MockHttpServletRequest logoutReq = new MockHttpServletRequest();
        logoutReq.setCookies(rotatedAccessCookie, rotatedRefreshCookie);
        final MockHttpServletResponse logoutResponse = new MockHttpServletResponse();

        authController.logout(null, logoutReq, logoutResponse);

        assertThat(logoutResponse.getCookie("accessToken").getMaxAge()).isZero();
        assertThat(logoutResponse.getCookie("refreshToken").getMaxAge()).isZero();

        verify(valueOps).set(
                eq("auth:revoked:access:" + newAccessParsed.jti()),
                eq("revoked"),
                any(Duration.class));
        verify(refreshTokenRepository, atLeastOnce()).revokeAllForUser(userId);
        verify(valueOps, atLeastOnce()).set(
                eq("auth:revoked:user:" + tenantId + ":" + userId),
                any(String.class),
                eq(Duration.ofSeconds(jwtProperties.accessTokenTtlSeconds())));
    }

    @Test
    void refreshRejectsSuspendedTenantAndPersistsExpiredRevocation() {
        final UserDetail userDetail = UserDetail.builder()
                .userId(userId)
                .tenantId(tenantId)
                .schemaName("tenant_acme")
                .username("alice")
                .enabled(true)
                .deleted(false)
                .accountNonExpired(true)
                .accountNonLocked(true)
                .credentialsNonExpired(true)
                .build();

        final String jti = UUID.randomUUID().toString();
        final String refreshJwt = jwtTokenService.issueRefreshToken(userDetail, jti);

        when(tenantValidationService.isTenantActive(tenantId)).thenReturn(false);
        assertThatThrownBy(() -> authService.refresh(refreshJwt))
                .isInstanceOf(InvalidTenantStateException.class);

        when(tenantValidationService.isTenantActive(tenantId)).thenReturn(true);
        final RefreshToken expiredToken = RefreshToken.builder()
                .id(UUID.randomUUID())
                .jti(jti)
                .userId(userId)
                .expiresAt(Instant.now().minusSeconds(30))
                .revoked(false)
                .build();
        when(refreshTokenRepository.findByJtiForUpdate(jti)).thenReturn(Optional.of(expiredToken));

        assertThatThrownBy(() -> authService.refresh(refreshJwt))
                .isInstanceOf(TokenExpiredDomainException.class);
        assertThat(expiredToken.isRevoked()).isTrue();
    }

    @Test
    void refreshReuseTriggersUserAndRedisRevocation() {
        final UserDetail userDetail = UserDetail.builder()
                .userId(userId)
                .tenantId(tenantId)
                .schemaName("tenant_acme")
                .username("alice")
                .enabled(true)
                .deleted(false)
                .accountNonExpired(true)
                .accountNonLocked(true)
                .credentialsNonExpired(true)
                .build();
        final String reusedJti = UUID.randomUUID().toString();
        final String reusedJwt = jwtTokenService.issueRefreshToken(userDetail, reusedJti);

        final RefreshToken alreadyRevoked = RefreshToken.builder()
                .id(UUID.randomUUID())
                .jti(reusedJti)
                .userId(userId)
                .expiresAt(Instant.now().plusSeconds(3600))
                .revoked(true)
                .replacedByJti(UUID.randomUUID().toString())
                .build();
        when(refreshTokenRepository.findByJtiForUpdate(reusedJti)).thenReturn(Optional.of(alreadyRevoked));

        assertThatThrownBy(() -> authService.refresh(reusedJwt))
                .isInstanceOf(TokenReuseDetectedException.class);

        verify(refreshTokenRepository).revokeAllForUser(userId);
        verify(valueOps).set(
                eq("auth:revoked:user:" + tenantId + ":" + userId),
                any(String.class),
                eq(Duration.ofSeconds(jwtProperties.accessTokenTtlSeconds())));
    }

    @Test
    void sameSecondTokenIssuedAfterRevocationIsNotRejected() throws Exception {
        final UserDetail userDetail = UserDetail.from(
                UserCredentialView.builder()
                        .id(userId)
                        .username("alice")
                        .email("alice@acme.com")
                        .passwordHash("encoded")
                        .enabled(true)
                        .deleted(false)
                        .roles(Set.of(RoleName.USER))
                        .permissions(Set.of(PermissionName.USER_READ))
                        .build(),
                tenantId,
                "tenant_acme"
        );

        final AtomicReference<String> storedCutoff = new AtomicReference<>();
        doAnswer(inv -> {
            storedCutoff.set(inv.getArgument(1));
            return null;
        }).when(valueOps).set(eq("auth:revoked:user:" + tenantId + ":" + userId), anyString(), any(Duration.class));
        when(valueOps.get("auth:revoked:user:" + tenantId + ":" + userId))
                .thenAnswer(_ -> storedCutoff.get());

        final ParsedToken beforeRevocation = jwtTokenService.parseAndValidate(jwtTokenService.issueAccessToken(userDetail));
        Thread.sleep(5);
        revocationService.revokeAllUserAccessTokens(tenantId, userId);
        Thread.sleep(5);
        final ParsedToken afterRevocation = jwtTokenService.parseAndValidate(jwtTokenService.issueAccessToken(userDetail));

        assertThat(revocationService.isAccessTokenRevoked(
                beforeRevocation.jti(), tenantId, userId, beforeRevocation.issuedAt())).isTrue();
        assertThat(revocationService.isAccessTokenRevoked(
                afterRevocation.jti(), tenantId, userId, afterRevocation.issuedAt())).isFalse();
    }
}
