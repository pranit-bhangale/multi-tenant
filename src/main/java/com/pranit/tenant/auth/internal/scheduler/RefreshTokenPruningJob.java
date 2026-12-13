package com.pranit.tenant.auth.internal.scheduler;

import com.pranit.tenant.auth.internal.repository.RefreshTokenJpaRepository;
import com.pranit.tenant.tenancy.api.TenantContext;
import com.pranit.tenant.tenancy.api.TenantSchemaResolver;
import com.pranit.tenant.tenancy.api.TenantSchemaResolver.ResolvedTenant;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * Periodic PostgreSQL housekeeping job removing expired and stale revoked rows from
 * {@code refresh_tokens} across both {@code platform} and all provisioned tenant schemas.
 */
@Slf4j
@Component
public final class RefreshTokenPruningJob {

    private static final Duration RETENTION = Duration.ofDays(7);

    private final RefreshTokenJpaRepository refreshTokenRepository;
    private final TenantSchemaResolver tenantSchemaResolver;
    private final TransactionTemplate requiresNewTx;

    public RefreshTokenPruningJob(
            final RefreshTokenJpaRepository refreshTokenRepository,
            final TenantSchemaResolver tenantSchemaResolver,
            final PlatformTransactionManager transactionManager
    ) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.tenantSchemaResolver = tenantSchemaResolver;
        this.requiresNewTx = new TransactionTemplate(transactionManager);
        this.requiresNewTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @Scheduled(cron = "${security.jwt.refresh-token-prune-cron:0 0 */6 * * *}")
    public void pruneExpiredTokens() {
        final Instant cutoff = Instant.now().minus(RETENTION);
        int totalDeleted = pruneSchema(null, TenantContext.PLATFORM_SCHEMA, cutoff);
        for (final ResolvedTenant tenant : tenantSchemaResolver.findAllProvisionedTenants()) {
            totalDeleted += pruneSchema(tenant.tenantId(), tenant.schemaName(), cutoff);
        }
        if (totalDeleted > 0) {
            log.info("Pruned {} expired/stale revoked refresh token(s) across schemas.", totalDeleted);
        }
    }

    private int pruneSchema(final UUID tenantId, final String schemaName, final Instant cutoff) {
        try {
            final Integer deleted = TenantContext.callWithTenant(
                    tenantId, schemaName, () -> requiresNewTx
                            .execute(_ -> refreshTokenRepository.deleteExpiredOrStaleRevoked(cutoff)));
            return deleted != null ? deleted : 0;
        } catch (final RuntimeException ex) {
            log.warn("Skipped refresh token pruning for schema '{}': {}", schemaName, ex.getMessage());
            return 0;
        }
    }
}
