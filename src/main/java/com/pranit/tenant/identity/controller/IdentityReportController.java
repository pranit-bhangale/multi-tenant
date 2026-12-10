package com.pranit.tenant.identity.controller;

import com.pranit.tenant.identity.application.dto.TenantRbacReportResponse;
import com.pranit.tenant.identity.application.service.IdentityReportService;
import com.pranit.tenant.shared.api.dto.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * REST controller exposing complex analytical RBAC reports powered by jOOQ
 * within the active tenant PostgreSQL schema.
 */
@RestController
@RequestMapping("/api/v1/reports/identity")
@RequiredArgsConstructor
@Tag(name = "Identity Analytics (jOOQ)", description = "Complex multi-join tenant RBAC reports powered by jOOQ")
public final class IdentityReportController {

    private final IdentityReportService reportService;

    /**
     * Executes a multi-table jOOQ aggregation report across {@code users}, {@code user_roles},
     * {@code roles}, {@code role_permissions}, and {@code permissions}.
     */
    @Operation(summary = "Generate full tenant RBAC analytical report via jOOQ")
    @GetMapping(value = "/rbac-matrix", version = "v1")
    public ResponseEntity<ApiResponse<TenantRbacReportResponse>> getRbacReport(
            @RequestParam(defaultValue = "false") final boolean includeDeleted
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                reportService.getTenantRbacReport(includeDeleted),
                "Tenant RBAC analytical report generated."));
    }

    /**
     * Returns the per-user effective roles and permissions matrix via jOOQ {@code array_agg}.
     */
    @Operation(summary = "Generate per-user effective access matrix via jOOQ")
    @GetMapping(value = "/users-summary", version = "v1")
    public ResponseEntity<ApiResponse<List<TenantRbacReportResponse.UserAccessRow>>> getUsersMatrix(
            @RequestParam(defaultValue = "false") final boolean includeDeleted
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                reportService.getUsersAccessMatrix(includeDeleted),
                "User access matrix generated."));
    }
}
