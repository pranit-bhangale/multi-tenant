package com.pranit.tenant.identity.application.service.impl;

import com.pranit.tenant.identity.application.dto.TenantRbacReportResponse;
import com.pranit.tenant.identity.application.service.IdentityReportService;
import com.pranit.tenant.identity.internal.repository.jooq.IdentityReportJooqRepository;
import com.pranit.tenant.identity.internal.repository.jooq.IdentityReportJooqRepository.UserCountMetrics;
import com.pranit.tenant.tenancy.api.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Analytical reporting service executing independent jOOQ RBAC queries concurrently on
 * Java 25 virtual threads with deterministic {@link TenantContext} propagation.
 */
@Service
@RequiredArgsConstructor
public final class IdentityReportServiceImpl implements IdentityReportService {

    private final IdentityReportJooqRepository reportRepository;

    @Override
    public TenantRbacReportResponse getTenantRbacReport(final boolean includeDeleted) {
        final UUID tenantId = TenantContext.getCurrentTenant();
        final String schema = TenantContext.requireCurrentTenantSchema();

        try (var virtualExecutor = Executors.newThreadPerTaskExecutor(
                Thread.ofVirtual().name("jooq-report-", 0).factory())) {

            final CompletableFuture<UserCountMetrics> metricsFuture = CompletableFuture.supplyAsync(
                    () -> TenantContext.callWithTenant(tenantId, schema, reportRepository::fetchUserCountMetrics),
                    virtualExecutor);

            final CompletableFuture<List<TenantRbacReportResponse.RoleBreakdownRow>> rolesFuture = CompletableFuture.supplyAsync(
                    () -> TenantContext.callWithTenant(tenantId, schema, reportRepository::fetchRoleBreakdown),
                    virtualExecutor);

            final CompletableFuture<List<TenantRbacReportResponse.UserAccessRow>> matrixFuture = CompletableFuture.supplyAsync(
                    () -> TenantContext.callWithTenant(tenantId, schema,
                            () -> reportRepository.fetchUsersAccessMatrix(includeDeleted)),
                    virtualExecutor);

            CompletableFuture.allOf(metricsFuture, rolesFuture, matrixFuture)
                    .orTimeout(10, TimeUnit.SECONDS)
                    .join();

            final UserCountMetrics metrics = metricsFuture.join();
            return TenantRbacReportResponse.builder()
                    .tenantSchema(schema)
                    .totalUsers(metrics.total())
                    .activeUsers(metrics.active())
                    .disabledUsers(metrics.disabled())
                    .softDeletedUsers(metrics.softDeleted())
                    .roleBreakdown(rolesFuture.join())
                    .userAccessMatrix(matrixFuture.join())
                    .generatedAt(Instant.now())
                    .build();
        }
    }

    @Override
    public List<TenantRbacReportResponse.UserAccessRow> getUsersAccessMatrix(final boolean includeDeleted) {
        TenantContext.requireCurrentTenantSchema();
        return reportRepository.fetchUsersAccessMatrix(includeDeleted);
    }
}
