package com.pranit.tenant.tenancy.application.service.impl;

import com.pranit.tenant.shared.infrastructure.export.ExportFormat;
import com.pranit.tenant.shared.infrastructure.export.ExportReportData;
import com.pranit.tenant.shared.infrastructure.export.ExportedDocument;
import com.pranit.tenant.shared.infrastructure.export.ReportExportService;
import com.pranit.tenant.tenancy.api.TenantContext;
import com.pranit.tenant.tenancy.application.dto.TenantReportResponse;
import com.pranit.tenant.tenancy.application.dto.TenantReportResponse.StatusBreakdownRow;
import com.pranit.tenant.tenancy.application.dto.TenantReportResponse.TenantSummaryRow;
import com.pranit.tenant.tenancy.application.service.TenantReportService;
import com.pranit.tenant.tenancy.internal.repository.jooq.TenantReportJooqRepository;
import com.pranit.tenant.tenancy.internal.repository.jooq.TenantReportJooqRepository.TenantMetrics;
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
 * Platform-wide tenant governance reporting service executing concurrent jOOQ queries
 * against {@code platform.tenants} and rendering CSV/JSON/PDF exports.
 */
@Service
public final class TenantReportServiceImpl implements TenantReportService {

    private final TenantReportJooqRepository reportRepository;
    private final ReportExportService exportService;
    private final Executor reportExecutor;

    public TenantReportServiceImpl(
            final TenantReportJooqRepository reportRepository,
            final ReportExportService exportService,
            @Qualifier("provisioningExecutor") final Executor reportExecutor
    ) {
        this.reportRepository = reportRepository;
        this.exportService = exportService;
        this.reportExecutor = reportExecutor;
    }

    @Override
    public TenantReportResponse getPlatformTenantReport(final boolean includeDeleted) {
        return TenantContext.callWithTenant(null, TenantContext.PLATFORM_SCHEMA, () -> {
            final CompletableFuture<TenantMetrics> metricsFuture = CompletableFuture.supplyAsync(
                    reportRepository::fetchTenantMetrics, reportExecutor);
            final CompletableFuture<List<StatusBreakdownRow>> breakdownFuture = CompletableFuture.supplyAsync(
                    reportRepository::fetchStatusBreakdown, reportExecutor);
            final CompletableFuture<List<TenantSummaryRow>> rowsFuture = CompletableFuture.supplyAsync(
                    () -> reportRepository.fetchTenantSummaries(includeDeleted), reportExecutor);

            CompletableFuture.allOf(metricsFuture, breakdownFuture, rowsFuture)
                    .orTimeout(10, TimeUnit.SECONDS)
                    .join();

            final TenantMetrics metrics = metricsFuture.join();
            return TenantReportResponse.builder()
                    .totalTenants(metrics.total())
                    .activeTenants(metrics.active())
                    .pendingTenants(metrics.pending())
                    .provisioningTenants(metrics.provisioning())
                    .approvedTenants(metrics.approved())
                    .suspendedTenants(metrics.suspended())
                    .inactiveTenants(metrics.inactive())
                    .deletedTenants(metrics.deleted())
                    .statusBreakdown(breakdownFuture.join())
                    .tenants(rowsFuture.join())
                    .generatedAt(Instant.now())
                    .build();
        });
    }

    @Override
    public ExportedDocument exportPlatformTenantReport(final ExportFormat format, final boolean includeDeleted) {
        final TenantReportResponse report = getPlatformTenantReport(includeDeleted);

        final Map<String, String> summary = new LinkedHashMap<>();
        summary.put("Total", String.valueOf(report.totalTenants()));
        summary.put("Active", String.valueOf(report.activeTenants()));
        summary.put("Pending", String.valueOf(report.pendingTenants()));
        summary.put("Approved", String.valueOf(report.approvedTenants()));
        summary.put("Suspended", String.valueOf(report.suspendedTenants()));
        summary.put("Inactive", String.valueOf(report.inactiveTenants()));

        final List<List<String>> rows = report.tenants().stream()
                .map(row -> List.of(
                        row.companyName(),
                        row.companyCode(),
                        row.schemaName(),
                        row.status().name(),
                        row.adminUsername(),
                        row.adminEmail(),
                        row.createdAt() != null ? row.createdAt().toString() : ""
                ))
                .toList();

        final ExportReportData exportData = ExportReportData.builder()
                .title("Platform Tenant Governance Report")
                .subtitle("Schema: platform | Generated: " + report.generatedAt())
                .summaryMetrics(summary)
                .headers(List.of("Company Name", "Code", "Schema", "Status", "Admin Username", "Admin Email", "Created At"))
                .rows(rows)
                .rawPayload(report)
                .baseFilename("platform-tenant-report")
                .build();

        return exportService.export(format, exportData);
    }
}
