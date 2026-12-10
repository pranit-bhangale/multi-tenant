package com.pranit.tenant.identity.application.dto;

import lombok.Builder;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Complex jOOQ analytical report summarizing RBAC distribution and effective user permissions
 * within the active tenant schema.
 */
@Builder
public record TenantRbacReportResponse(
        String tenantSchema,
        long totalUsers,
        long activeUsers,
        long disabledUsers,
        long softDeletedUsers,
        List<RoleBreakdownRow> roleBreakdown,
        List<UserAccessRow> userAccessMatrix,
        Instant generatedAt
) {

    public TenantRbacReportResponse {
        roleBreakdown = roleBreakdown == null ? List.of() : List.copyOf(roleBreakdown);
        userAccessMatrix = userAccessMatrix == null ? List.of() : List.copyOf(userAccessMatrix);
        if (generatedAt == null) {
            generatedAt = Instant.now();
        }
    }

    /**
     * Per-role aggregation row produced by jOOQ multi-table joins.
     */
    @Builder
    public record RoleBreakdownRow(
            String roleName,
            String description,
            long assignedUserCount,
            long assignedPermissionCount
    ) {
    }

    /**
     * Per-user effective access projection aggregated in SQL using {@code array_agg}.
     */
    @Builder
    public record UserAccessRow(
            UUID userId,
            String username,
            String email,
            boolean enabled,
            boolean deleted,
            Set<String> roles,
            Set<String> effectivePermissions
    ) {
        public UserAccessRow {
            roles = roles == null ? Set.of() : Set.copyOf(roles);
            effectivePermissions = effectivePermissions == null ? Set.of() : Set.copyOf(effectivePermissions);
        }
    }
}
