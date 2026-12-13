package com.pranit.tenant.tenancy.application.dto;

import com.pranit.tenant.tenancy.internal.domain.entity.TenantStatus;
import lombok.Builder;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Platform-wide tenant governance analytical report aggregated via jOOQ over {@code platform.tenants}.
 */
@Builder
public record TenantReportResponse(
        long totalTenants,
        long activeTenants,
        long pendingTenants,
        long provisioningTenants,
        long approvedTenants,
        long suspendedTenants,
        long inactiveTenants,
        long deletedTenants,
        List<StatusBreakdownRow> statusBreakdown,
        List<TenantSummaryRow> tenants,
        Instant generatedAt
) {
    public TenantReportResponse {
        statusBreakdown = statusBreakdown == null ? List.of() : List.copyOf(statusBreakdown);
        tenants = tenants == null ? List.of() : List.copyOf(tenants);
        if (generatedAt == null) generatedAt = Instant.now();
    }

    @Builder
    public record StatusBreakdownRow(
            TenantStatus status,
            long count
    ) {
    }

    @Builder
    public record TenantSummaryRow(
            UUID tenantId,
            String companyName,
            String companyCode,
            String schemaName,
            String email,
            TenantStatus status,
            boolean deleted,
            String adminUsername,
            String adminEmail,
            Instant createdAt,
            Instant updatedAt
    ) {
    }
}
