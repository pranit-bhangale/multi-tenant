package com.pranit.tenant.auth.application.service.impl;

import com.pranit.tenant.auth.application.dto.AuthTokenResponse;
import com.pranit.tenant.auth.application.dto.LoginRequest;
import com.pranit.tenant.auth.application.dto.RegisterRequest;
import com.pranit.tenant.auth.application.service.AuthService;
import com.pranit.tenant.auth.internal.domain.entity.RefreshToken;
import com.pranit.tenant.auth.internal.repository.RefreshTokenJpaRepository;
import com.pranit.tenant.identity.api.UserAuthGateway;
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
import com.pranit.tenant.shared.api.exception.InvalidTenantStateException;
import com.pranit.tenant.shared.api.exception.TokenExpiredDomainException;
import com.pranit.tenant.shared.api.exception.TokenReuseDetectedException;
import com.pranit.tenant.shared.api.exception.UnauthorizedAccessException;
import com.pranit.tenant.tenancy.api.TenantContext;
import com.pranit.tenant.tenancy.api.TenantSchemaResolver;
import com.pranit.tenant.tenancy.api.TenantSchemaResolver.ResolvedTenant;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;

/**
 * {@link AuthService} implementation handling:
 * <ul>
 *   <li>Platform Admin login without {@code companyCode} (targeting {@code platform} schema).</li>
 *   <li>Tenant user login and registration validated against an approved/active {@code companyCode}.</li>
 *   <li>Single-use refresh token rotation with committed reuse revocation (no {@code familyId} required).</li>
 *   <li>Concurrent virtual-thread revocation of both access (Redis) and refresh (PostgreSQL) tokens on logout.</li>
 *   <li>{@code USER_WELCOME} email dispatch via {@link EmailRouter} on user registration.</li>
 * </ul>
 */
@Slf4j
@Service
public final class AuthServiceImpl implements AuthService {

    private final TenantSchemaResolver tenantSchemaResolver;
    private final UserAuthGateway userAuthGateway;
    private final AuthenticationManager authenticationManager;
    private final UserDetailService userDetailService;
    private final JwtTokenService jwtTokenService;
    private final TokenRevocationService tokenRevocationService;
    private final TokenCookieService tokenCookieService;
    private final RefreshTokenJpaRepository refreshTokenRepository;
    private final EmailRouter emailRouter;
    private final Executor authVirtualExecutor;
    private final TransactionTemplate requiredTx;
    private final TransactionTemplate requiresNewTx;

    public AuthServiceImpl(
            final TenantSchemaResolver tenantSchemaResolver,
            final UserAuthGateway userAuthGateway,
            final AuthenticationManager authenticationManager,
            final UserDetailService userDetailService,
            final JwtTokenService jwtTokenService,
            final TokenRevocationService tokenRevocationService,
            final TokenCookieService tokenCookieService,
            final RefreshTokenJpaRepository refreshTokenRepository,
            final EmailRouter emailRouter,
            @Qualifier("authVirtualExecutor") final Executor authVirtualExecutor,
            final PlatformTransactionManager transactionManager
    ) {
        this.tenantSchemaResolver = tenantSchemaResolver;
        this.userAuthGateway = userAuthGateway;
        this.authenticationManager = authenticationManager;
        this.userDetailService = userDetailService;
        this.jwtTokenService = jwtTokenService;
        this.tokenRevocationService = tokenRevocationService;
        this.tokenCookieService = tokenCookieService;
        this.refreshTokenRepository = refreshTokenRepository;
        this.emailRouter = emailRouter;
        this.authVirtualExecutor = authVirtualExecutor;
        this.requiredTx = new TransactionTemplate(transactionManager);
        this.requiresNewTx = new TransactionTemplate(transactionManager);
        this.requiresNewTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @Override
    public UserSummary register(final RegisterRequest request) {
        final ResolvedTenant tenant = resolveApprovedOrActiveTenant(request.companyCode());

        return TenantContext.callWithTenant(tenant.tenantId(), tenant.schemaName(), () ->
                requiredTx.execute(status -> {
                    final UserSummary created = userAuthGateway.registerStandardUser(
                            request.username(),
                            request.email(),
                            request.password()
                    );

                    final UserWelcomeEvent event = UserWelcomeEvent.builder()
                            .email(created.email())
                            .username(created.username())
                            .companyCode(tenant.companyCode())
                            .loginLink(emailRouter.buildLoginLink(tenant.companyCode()))
                            .build();

                    if (TransactionSynchronizationManager.isSynchronizationActive()) {
                        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                            @Override
                            public void afterCommit() {
                                emailRouter.send(event, EmailPurpose.USER_WELCOME);
                            }
                        });
                    } else {
                        emailRouter.send(event, EmailPurpose.USER_WELCOME);
                    }

                    log.info("Registered user '{}' in schema '{}' and queued USER_WELCOME email",
                            created.username(), tenant.schemaName());
                    return created;
                }));
    }

    @Override
    public AuthTokenResponse login(final LoginRequest request, final HttpServletResponse response) {
        final UUID targetTenantId;
        final String targetSchema;

        if (request.companyCode() == null || request.companyCode().isBlank()) {
            // Platform Admin login does not require a companyCode
            targetTenantId = null;
            targetSchema = TenantContext.PLATFORM_SCHEMA;
        } else {
            final ResolvedTenant tenant = resolveApprovedOrActiveTenant(request.companyCode());
            targetTenantId = tenant.tenantId();
            targetSchema = tenant.schemaName();
        }

        final IssuedSession session = TenantContext.callWithTenant(targetTenantId, targetSchema, () ->
                requiredTx.execute(status -> {
                    final UserDetail userDetail = authenticateCredentials(request.username(), request.password());

                    final String refreshJti = UUID.randomUUID().toString();
                    final Instant now = Instant.now();

                    refreshTokenRepository.save(RefreshToken.builder()
                            .jti(refreshJti)
                            .userId(userDetail.userId())
                            .expiresAt(now.plusSeconds(jwtTokenService.refreshTokenTtlSeconds()))
                            .revoked(false)
                            .build());

                    final String accessToken = jwtTokenService.issueAccessToken(userDetail);
                    final String refreshToken = jwtTokenService.issueRefreshToken(userDetail, refreshJti);

                    return new IssuedSession(accessToken, refreshToken, buildTokenResponse(userDetail));
                }));

        tokenCookieService.attachTokenCookies(response, session.accessToken(), session.refreshToken());
        return session.metadata();
    }

    @Override
    public AuthTokenResponse refresh(
            final String bodyRefreshToken,
            final HttpServletRequest request,
            final HttpServletResponse response
    ) {
        final String rawRefreshToken = tokenCookieService.resolveRefreshToken(request, bodyRefreshToken)
                .orElseThrow(() -> new UnauthorizedAccessException("Refresh token is required."));

        final ParsedToken parsed = jwtTokenService.parseAndValidate(rawRefreshToken);
        if (!parsed.isRefreshToken()) {
            throw new UnauthorizedAccessException("Provided token is not a refresh token.");
        }

        final String jti = parsed.jti();
        final UUID userId = parsed.userId();
        final UUID tenantId = parsed.tenantId();
        final String schema = resolveSchema(parsed, tenantId);

        final IssuedSession rotated = TenantContext.callWithTenant(tenantId, schema, () ->
                requiredTx.execute(status -> {
                    final RefreshToken existing = refreshTokenRepository.findByJtiForUpdate(jti)
                            .orElseThrow(() -> new UnauthorizedAccessException("Unknown refresh token."));

                    if (!existing.getUserId().equals(userId)) {
                        throw new UnauthorizedAccessException("Refresh token ownership mismatch.");
                    }

                    if (existing.isRevoked()) {
                        revokeCompromisedSessionAsync(tenantId, schema, userId);
                        throw new TokenReuseDetectedException(
                                "Refresh token reuse detected. All sessions for user were revoked.",
                                Map.of("userId", userId));
                    }

                    final Instant now = Instant.now();
                    if (!existing.getExpiresAt().isAfter(now)) {
                        existing.setRevoked(true);
                        refreshTokenRepository.save(existing);
                        throw new TokenExpiredDomainException("Refresh token has expired.");
                    }

                    final UserDetail userDetail = userDetailService.loadUserById(userId);
                    if (!userDetail.isEnabled()) {
                        throw new UnauthorizedAccessException("User account is disabled or deleted.");
                    }

                    final String newRefreshJti = UUID.randomUUID().toString();
                    existing.setRevoked(true);
                    existing.setReplacedByJti(newRefreshJti);
                    refreshTokenRepository.save(existing);

                    refreshTokenRepository.save(RefreshToken.builder()
                            .jti(newRefreshJti)
                            .userId(userId)
                            .expiresAt(now.plusSeconds(jwtTokenService.refreshTokenTtlSeconds()))
                            .revoked(false)
                            .build());

                    final String newAccessToken = jwtTokenService.issueAccessToken(userDetail);
                    final String newRefreshToken = jwtTokenService.issueRefreshToken(userDetail, newRefreshJti);

                    return new IssuedSession(newAccessToken, newRefreshToken, buildTokenResponse(userDetail));
                }));

        tokenCookieService.attachTokenCookies(response, rotated.accessToken(), rotated.refreshToken());
        return rotated.metadata();
    }

    @Override
    public void logout(
            final String bodyRefreshToken,
            final HttpServletRequest request,
            final HttpServletResponse response
    ) {
        final Optional<String> accessToken = tokenCookieService.resolveAccessToken(request);
        final Optional<String> refreshToken = tokenCookieService.resolveRefreshToken(request, bodyRefreshToken);

        final CompletableFuture<Void> revokeAccessFuture = CompletableFuture.runAsync(
                () -> accessToken.ifPresent(this::revokeAccessTokenQuietly),
                authVirtualExecutor
        );

        final CompletableFuture<Void> revokeRefreshFuture = CompletableFuture.runAsync(
                () -> refreshToken.ifPresent(this::revokeRefreshTokenQuietly),
                authVirtualExecutor
        );

        CompletableFuture.allOf(revokeAccessFuture, revokeRefreshFuture)
                .orTimeout(5, TimeUnit.SECONDS)
                .join();
        tokenCookieService.clearTokenCookies(response);
        SecurityContextHolder.clearContext();
    }

    private UserDetail authenticateCredentials(final String username, final String password) {
        try {
            final Authentication authentication = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(username.trim(), password));
            if (!(authentication.getPrincipal() instanceof UserDetail userDetail)) {
                throw new UnauthorizedAccessException("Invalid authentication principal.");
            }
            return userDetail;
        } catch (final DisabledException ex) {
            throw new UnauthorizedAccessException("User account is disabled or deleted.");
        } catch (final BadCredentialsException ex) {
            throw new UnauthorizedAccessException("Invalid username or password.");
        }
    }

    private void revokeAccessTokenQuietly(final String rawAccessToken) {
        try {
            final ParsedToken parsed = jwtTokenService.parseAndValidate(rawAccessToken);
            if (!parsed.isAccessToken()) {
                return;
            }
            tokenRevocationService.revokeAccessToken(parsed.jti(), parsed.expiresAt());
            log.info("Revoked access token jti={} in Redis on logout", parsed.jti());
        } catch (final RuntimeException ex) {
            log.debug("Ignoring invalid/expired access token during logout: {}", ex.getMessage());
        }
    }

    private void revokeRefreshTokenQuietly(final String rawRefreshToken) {
        try {
            final ParsedToken parsed = jwtTokenService.parseAndValidate(rawRefreshToken);
            if (!parsed.isRefreshToken()) {
                return;
            }
            final String schema = resolveSchema(parsed, parsed.tenantId());
            TenantContext.runWithTenant(parsed.tenantId(), schema, () ->
                    requiresNewTx.executeWithoutResult(status -> {
                        refreshTokenRepository.revokeAllForUser(parsed.userId());
                        tokenRevocationService.revokeAllUserAccessTokens(parsed.tenantId(), parsed.userId());
                    }));
            log.info("Revoked refresh tokens and Redis session for userId={} on logout", parsed.userId());
        } catch (final RuntimeException ex) {
            log.debug("Ignoring invalid/expired refresh token during logout: {}", ex.getMessage());
        }
    }

    private void revokeCompromisedSessionAsync(
            final UUID tenantId,
            final String schema,
            final UUID userId
    ) {
        final CompletableFuture<Void> dbRevoke = CompletableFuture.runAsync(() ->
                        TenantContext.runWithTenant(tenantId, schema, () ->
                                requiresNewTx.executeWithoutResult(status ->
                                        refreshTokenRepository.revokeAllForUser(userId))),
                authVirtualExecutor);

        final CompletableFuture<Void> redisRevoke = CompletableFuture.runAsync(() ->
                        tokenRevocationService.revokeAllUserAccessTokens(tenantId, userId),
                authVirtualExecutor);

        CompletableFuture.allOf(dbRevoke, redisRevoke)
                .orTimeout(5, TimeUnit.SECONDS)
                .join();
    }

    private ResolvedTenant resolveApprovedOrActiveTenant(final String companyCode) {
        final ResolvedTenant tenant = tenantSchemaResolver.resolveByCompanyCode(companyCode);
        if (!tenant.active()) {
            throw new InvalidTenantStateException(
                    "Tenant '" + tenant.companyCode() + "' is not active (current status: "
                            + tenant.status() + "). Platform admin activation is required.");
        }
        return tenant;
    }

    private String resolveSchema(final ParsedToken parsed, final UUID tenantId) {
        if (parsed.schemaName() != null && !parsed.schemaName().isBlank()) {
            return parsed.schemaName();
        }
        return tenantId == null
                ? TenantContext.PLATFORM_SCHEMA
                : tenantSchemaResolver.resolveTenantSchema(tenantId);
    }

    private AuthTokenResponse buildTokenResponse(final UserDetail userDetail) {
        return AuthTokenResponse.builder()
                .expiresInSeconds(jwtTokenService.accessTokenTtlSeconds())
                .tenantId(userDetail.tenantId())
                .schemaName(userDetail.schemaName())
                .username(userDetail.getUsername())
                .roles(userDetail.roles())
                .permissions(userDetail.permissions())
                .build();
    }

    private record IssuedSession(
            String accessToken,
            String refreshToken,
            AuthTokenResponse metadata
    ) {
    }
}
