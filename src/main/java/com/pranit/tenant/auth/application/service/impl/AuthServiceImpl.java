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
import com.pranit.tenant.security.api.TokenRevocationService;
import com.pranit.tenant.security.api.UserDetail;
import com.pranit.tenant.security.api.UserDetailService;
import com.pranit.tenant.shared.api.exception.InvalidTenantStateException;
import com.pranit.tenant.shared.api.exception.TokenExpiredDomainException;
import com.pranit.tenant.shared.api.exception.TokenReuseDetectedException;
import com.pranit.tenant.shared.api.exception.UnauthorizedAccessException;
import com.pranit.tenant.shared.infrastructure.transaction.AfterCommitRunner;
import com.pranit.tenant.tenancy.api.TenantContext;
import com.pranit.tenant.tenancy.api.TenantSchemaResolver;
import com.pranit.tenant.tenancy.api.TenantSchemaResolver.ResolvedTenant;
import com.pranit.tenant.tenancy.api.TenantValidationService;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;

/**
 * {@link AuthService} implementation handling:
 * <ul>
 *   <li>Platform Admin login without {@code companyCode} (targeting {@code platform} schema).</li>
 *   <li>Tenant user login and registration validated against an {@code ACTIVE} {@code companyCode}.</li>
 *   <li>Single-use refresh token rotation with committed expiry persistence and lock-safe reuse revocation.</li>
 *   <li>Concurrent virtual-thread revocation of all user access (Redis) and refresh (PostgreSQL) tokens on logout.</li>
 *   <li>{@code USER_WELCOME} email dispatch via {@link EmailRouter} on user registration.</li>
 * </ul>
 */
@Slf4j
@Service
public final class AuthServiceImpl implements AuthService {

    private final TenantSchemaResolver tenantSchemaResolver;
    private final TenantValidationService tenantValidationService;
    private final UserAuthGateway userAuthGateway;
    private final AuthenticationManager authenticationManager;
    private final UserDetailService userDetailService;
    private final JwtTokenService jwtTokenService;
    private final TokenRevocationService tokenRevocationService;
    private final RefreshTokenJpaRepository refreshTokenRepository;
    private final EmailRouter emailRouter;
    private final Executor authVirtualExecutor;
    private final TransactionTemplate requiredTx;
    private final TransactionTemplate requiresNewTx;

    public AuthServiceImpl(
            final TenantSchemaResolver tenantSchemaResolver,
            final TenantValidationService tenantValidationService,
            final UserAuthGateway userAuthGateway,
            final AuthenticationManager authenticationManager,
            final UserDetailService userDetailService,
            final JwtTokenService jwtTokenService,
            final TokenRevocationService tokenRevocationService,
            final RefreshTokenJpaRepository refreshTokenRepository,
            final EmailRouter emailRouter,
            @Qualifier("authVirtualExecutor") final Executor authVirtualExecutor,
            final PlatformTransactionManager transactionManager
    ) {
        this.tenantSchemaResolver = tenantSchemaResolver;
        this.tenantValidationService = tenantValidationService;
        this.userAuthGateway = userAuthGateway;
        this.authenticationManager = authenticationManager;
        this.userDetailService = userDetailService;
        this.jwtTokenService = jwtTokenService;
        this.tokenRevocationService = tokenRevocationService;
        this.refreshTokenRepository = refreshTokenRepository;
        this.emailRouter = emailRouter;
        this.authVirtualExecutor = authVirtualExecutor;
        this.requiredTx = new TransactionTemplate(transactionManager);
        this.requiresNewTx = new TransactionTemplate(transactionManager);
        this.requiresNewTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @Override
    public UserSummary register(final RegisterRequest request) {
        final ResolvedTenant tenant = resolveActiveTenant(request.companyCode());
        return TenantContext.callWithTenant(tenant.tenantId(), tenant.schemaName(), () ->
                requiredTx.execute(_ -> {
                    final UserSummary created = userAuthGateway.registerStandardUser(
                            request.username(), request.email(), request.password()
                    );
                    final UserWelcomeEvent event = UserWelcomeEvent.builder()
                            .email(created.email())
                            .username(created.username())
                            .companyCode(tenant.companyCode())
                            .loginLink(emailRouter.buildLoginLink(tenant.companyCode()))
                            .build();
                    AfterCommitRunner.runAfterCommit(() -> emailRouter.send(event, EmailPurpose.USER_WELCOME));
                    log.info("Registered user '{}' in schema '{}' and queued USER_WELCOME email",
                            created.username(), tenant.schemaName());
                    return created;
                }));
    }

    @Override
    public IssuedSession login(final LoginRequest request) {
        final UUID targetTenantId;
        final String targetSchema;
        if (request.companyCode() == null || request.companyCode().isBlank()) {
            targetTenantId = null;
            targetSchema = TenantContext.PLATFORM_SCHEMA;
        } else {
            final ResolvedTenant tenant = resolveActiveTenant(request.companyCode());
            targetTenantId = tenant.tenantId();
            targetSchema = tenant.schemaName();
        }
        return TenantContext.callWithTenant(targetTenantId, targetSchema, () ->
                requiredTx.execute(_ -> {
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
    }

    @Override
    public IssuedSession refresh(final String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw new UnauthorizedAccessException("Refresh token is required.");
        }

        final ParsedToken parsed = jwtTokenService.parseAndValidate(rawRefreshToken);
        if (!parsed.isRefreshToken()) {
            throw new UnauthorizedAccessException("Provided token is not a refresh token.");
        }
        final String jti = parsed.jti();
        final UUID userId = parsed.userId();
        final UUID tenantId = parsed.tenantId();
        if (tenantId != null && !tenantValidationService.isTenantActive(tenantId)) {
            throw new InvalidTenantStateException(
                    "Tenant is not active. Platform admin activation is required.");
        }
        final String schema = resolveSchema(parsed, tenantId);

        final RefreshOutcome outcome = TenantContext.callWithTenant(tenantId, schema, () ->
                requiredTx.execute(_ -> rotateWithinTransaction(jti, userId)));

        return switch (outcome) {
            case RefreshOutcome.Rotated(final IssuedSession session) -> session;
            case RefreshOutcome.Expired() -> throw new TokenExpiredDomainException("Refresh token has expired.");
            case RefreshOutcome.ReuseDetected() -> {
                revokeAllUserSessionsAsync(tenantId, schema, userId);
                throw new TokenReuseDetectedException(
                        "Refresh token reuse detected. All sessions for user were revoked.",
                        Map.of("userId", userId));
            }
        };
    }

    @Override
    public void logout(final @Nullable String accessToken, final @Nullable String refreshToken) {
        final CompletableFuture<Void> revokeAccessFuture = (accessToken != null && !accessToken.isBlank())
                ? CompletableFuture.runAsync(() -> revokeAccessTokenQuietly(accessToken), authVirtualExecutor)
                : CompletableFuture.completedFuture(null);
        final CompletableFuture<Void> revokeRefreshFuture = (refreshToken != null && !refreshToken.isBlank())
                ? CompletableFuture.runAsync(() -> revokeRefreshTokenQuietly(refreshToken), authVirtualExecutor)
                : CompletableFuture.completedFuture(null);
        try {
            CompletableFuture.allOf(revokeAccessFuture, revokeRefreshFuture)
                    .orTimeout(5, TimeUnit.SECONDS)
                    .join();
        } catch (final RuntimeException ex) {
            log.warn("One or more async revocation tasks did not complete cleanly during logout: {}", ex.getMessage());
        }
    }

    private void revokeAccessTokenQuietly(final String rawAccessToken) {
        try {
            final ParsedToken parsed = jwtTokenService.parseAndValidate(rawAccessToken);
            if (!parsed.isAccessToken()) return;
            tokenRevocationService.revokeAccessToken(parsed.jti(), parsed.expiresAt());
            tokenRevocationService.revokeAllUserAccessTokens(parsed.tenantId(), parsed.userId());
            final String schema = resolveSchema(parsed, parsed.tenantId());
            TenantContext.runWithTenant(parsed.tenantId(), schema, () ->
                    requiresNewTx.executeWithoutResult(_ ->
                            refreshTokenRepository.revokeAllForUser(parsed.userId())));
            log.info("Revoked access token jti={} and all user sessions on logout for userId={}",
                    parsed.jti(), parsed.userId());
        } catch (final RuntimeException ex) {
            log.debug("Ignoring invalid/expired access token during logout: {}", ex.getMessage());
        }
    }

    private void revokeRefreshTokenQuietly(final String rawRefreshToken) {
        try {
            final ParsedToken parsed = jwtTokenService.parseAndValidate(rawRefreshToken);
            if (!parsed.isRefreshToken()) return;
            final String schema = resolveSchema(parsed, parsed.tenantId());
            TenantContext.runWithTenant(parsed.tenantId(), schema, () ->
                    requiresNewTx.executeWithoutResult(_ -> {
                        refreshTokenRepository.revokeAllForUser(parsed.userId());
                        tokenRevocationService.revokeAllUserAccessTokens(parsed.tenantId(), parsed.userId());
                    }));
            log.info("Revoked refresh tokens and Redis session for userId={} on logout", parsed.userId());
        } catch (final RuntimeException ex) {
            log.debug("Ignoring invalid/expired refresh token during logout: {}", ex.getMessage());
        }
    }

    private String resolveSchema(final ParsedToken parsed, final UUID tenantId) {
        if (parsed.schemaName() != null && !parsed.schemaName().isBlank()) return parsed.schemaName();
        return tenantId == null ? TenantContext.PLATFORM_SCHEMA : tenantSchemaResolver.resolveTenantSchema(tenantId);
    }

    private RefreshOutcome rotateWithinTransaction(final String jti, final UUID userId) {
        final RefreshToken existing = refreshTokenRepository.findByJtiForUpdate(jti)
                .orElseThrow(() -> new UnauthorizedAccessException("Unknown refresh token."));
        if (!existing.getUserId().equals(userId)) {
            throw new UnauthorizedAccessException("Refresh token ownership mismatch.");
        }
        if (existing.isRevoked()) {
            return new RefreshOutcome.ReuseDetected();
        }
        final Instant now = Instant.now();
        if (!existing.getExpiresAt().isAfter(now)) {
            existing.setRevoked(true);
            refreshTokenRepository.save(existing);
            return new RefreshOutcome.Expired();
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
        return new RefreshOutcome.Rotated(new IssuedSession(newAccessToken, newRefreshToken, buildTokenResponse(userDetail)));
    }

    /**
     * Revokes all active access tokens (Redis) and refresh tokens (PostgreSQL) for a user.
     */
    public void revokeAllUserSessionsAsync(final UUID tenantId, final String schema, final UUID userId) {
        final CompletableFuture<Void> dbRevoke = CompletableFuture.runAsync(() ->
                TenantContext.runWithTenant(tenantId, schema, () ->
                        requiresNewTx.executeWithoutResult(_ ->
                                refreshTokenRepository.revokeAllForUser(userId))), authVirtualExecutor
        );
        final CompletableFuture<Void> redisRevoke = CompletableFuture.runAsync(() ->
                tokenRevocationService.revokeAllUserAccessTokens(tenantId, userId), authVirtualExecutor
        );
        CompletableFuture.allOf(dbRevoke, redisRevoke)
                .orTimeout(5, TimeUnit.SECONDS)
                .join();
    }

    private UserDetail authenticateCredentials(final String username, final String password) {
        try {
            final Authentication authentication = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(username.trim(), password)
            );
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

    private ResolvedTenant resolveActiveTenant(final String companyCode) {
        final ResolvedTenant tenant = tenantSchemaResolver.resolveByCompanyCode(companyCode);
        if (!tenant.active()) {
            throw new InvalidTenantStateException(
                    "Tenant '" + tenant.companyCode() + "' is not active (current status: "
                            + tenant.status() + "). Platform admin activation is required.");
        }
        return tenant;
    }

    private sealed interface RefreshOutcome permits
            RefreshOutcome.Rotated,
            RefreshOutcome.Expired,
            RefreshOutcome.ReuseDetected {

        record Rotated(IssuedSession session) implements RefreshOutcome {
        }

        record Expired() implements RefreshOutcome {
        }

        record ReuseDetected() implements RefreshOutcome {
        }
    }
}
