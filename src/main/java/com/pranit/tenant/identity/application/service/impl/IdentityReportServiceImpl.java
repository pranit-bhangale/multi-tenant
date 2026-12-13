package com.pranit.tenant.identity.application.service.impl;

import com.pranit.tenant.identity.application.dto.TenantRbacReportResponse;
import com.pranit.tenant.identity.application.service.IdentityReportService;
import com.pranit.tenant.identity.internal.repository.jooq.IdentityReportJooqRepository;
import com.pranit.tenant.identity.internal.repository.jooq.IdentityReportJooqRepository.UserCountMetrics;
import com.pranit.tenant.shared.infrastructure.export.ExportFormat;
import com.pranit.tenant.shared.infrastructure.export.ExportReportData;
import com.pranit.tenant.shared.infrastructure.export.ExportedDocument;
import com.pranit.tenant.shared.infrastructure.export.ReportExportService;
import com.pranit.tenant.tenancy.api.TenantContext;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;

/**
 * Analytical reporting service executing independent jOOQ RBAC queries concurrently on
 * a managed virtual-thread executor with deterministic {@link TenantContext} propagation.
 */
@Service
public final class IdentityReportServiceImpl implements IdentityReportService {

    private final IdentityReportJooqRepository reportRepository;
    private final ReportExportService exportService;
    private final Executor reportExecutor;

    public IdentityReportServiceImpl(
            final IdentityReportJooqRepository reportRepository,
            final ReportExportService exportService,
            @Qualifier("identityReportExecutor") final Executor reportExecutor
    ) {
        this.reportRepository = reportRepository;
        this.exportService = exportService;
        this.reportExecutor = reportExecutor;
    }

    @Override
    public TenantRbacReportResponse getTenantRbacReport(final boolean includeDeleted) {
        final String schema = TenantContext.requireCurrentTenantSchema();

        final CompletableFuture<UserCountMetrics> metricsFuture = CompletableFuture.supplyAsync(
                reportRepository::fetchUserCountMetrics,
                reportExecutor);
        final CompletableFuture<List<TenantRbacReportResponse.RoleBreakdownRow>> rolesFuture = CompletableFuture.supplyAsync(
                reportRepository::fetchRoleBreakdown,
                reportExecutor);
        final CompletableFuture<List<TenantRbacReportResponse.UserAccessRow>> matrixFuture = CompletableFuture.supplyAsync(
                () -> reportRepository.fetchUsersAccessMatrix(includeDeleted),
                reportExecutor);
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

    @Override
    public List<TenantRbacReportResponse.UserAccessRow> getUsersAccessMatrix(final boolean includeDeleted) {
        TenantContext.requireCurrentTenantSchema();
        return reportRepository.fetchUsersAccessMatrix(includeDeleted);
    }

    @Override
    public ExportedDocument exportRbacReport(final ExportFormat format, final boolean includeDeleted) {
        final TenantRbacReportResponse report = getTenantRbacReport(includeDeleted);
        final Map<String, String> summary = new LinkedHashMap<>();
        summary.put("Schema", report.tenantSchema());
        summary.put("Total Users", String.valueOf(report.totalUsers()));
        summary.put("Active", String.valueOf(report.activeUsers()));
        summary.put("Disabled", String.valueOf(report.disabledUsers()));
        summary.put("Deleted", String.valueOf(report.softDeletedUsers()));
        final List<List<String>> rows = report.userAccessMatrix()
                .stream()
                .map(row -> List.of(
                        row.username(),
                        row.email(),
                        row.deleted() ? "DELETED" : (row.enabled() ? "ACTIVE" : "DISABLED"),
                        String.join("; ", row.roles()),
                        String.join("; ", row.effectivePermissions())
                ))
                .toList();
        final ExportReportData exportData = ExportReportData.builder()
                .title("Tenant RBAC Access Matrix Report")
                .subtitle("Schema: " + report.tenantSchema() + " | Generated: " + report.generatedAt())
                .summaryMetrics(summary)
                .headers(List.of("Username", "Email", "Status", "Roles", "Effective Permissions"))
                .rows(rows)
                .rawPayload(report)
                .baseFilename("rbac-report-" + report.tenantSchema())
                .build();
        return exportService.export(format, exportData);
    }
}
