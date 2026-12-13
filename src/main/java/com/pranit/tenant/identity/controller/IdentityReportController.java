package com.pranit.tenant.identity.controller;

import com.pranit.tenant.identity.application.dto.TenantRbacReportResponse;
import com.pranit.tenant.identity.application.service.IdentityReportService;
import com.pranit.tenant.shared.api.dto.ApiResponse;
import com.pranit.tenant.shared.infrastructure.export.ExportFormat;
import com.pranit.tenant.shared.infrastructure.export.ExportedDocument;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * REST controller exposing complex analytical RBAC reports and CSV/JSON/PDF exports
 * powered by jOOQ within the active tenant PostgreSQL schema.
 */
@RestController
@RequestMapping("/api/reports/identity")
@RequiredArgsConstructor
@Tag(name = "Identity Analytics (jOOQ)", description = "Complex multi-join tenant RBAC reports and exports powered by jOOQ")
public final class IdentityReportController {

    private final IdentityReportService reportService;

    @Operation(summary = "Generate full tenant RBAC analytical report via jOOQ")
    @GetMapping(value = "/rbac-matrix", version = "v1")
    @PreAuthorize("hasAuthority('PERM_REPORT_VIEW')")
    public ResponseEntity<ApiResponse<TenantRbacReportResponse>> getRbacReport(
            @RequestParam(defaultValue = "false") final boolean includeDeleted
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                reportService.getTenantRbacReport(includeDeleted),
                "Tenant RBAC analytical report generated."));
    }

    @Operation(summary = "Generate per-user effective access matrix via jOOQ")
    @GetMapping(value = "/users-summary", version = "v1")
    @PreAuthorize("hasAuthority('PERM_REPORT_VIEW')")
    public ResponseEntity<ApiResponse<List<TenantRbacReportResponse.UserAccessRow>>> getUsersMatrix(
            @RequestParam(defaultValue = "false") final boolean includeDeleted
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                reportService.getUsersAccessMatrix(includeDeleted),
                "User access matrix generated."));
    }

    @Operation(summary = "Export tenant RBAC analytical report as CSV, JSON, or PDF")
    @GetMapping(value = "/rbac-matrix/export", version = "v1")
    @PreAuthorize("hasAuthority('PERM_REPORT_EXPORT')")
    public ResponseEntity<byte[]> exportRbacReport(
            @RequestParam(defaultValue = "csv") final String format,
            @RequestParam(defaultValue = "false") final boolean includeDeleted
    ) {
        final ExportedDocument doc = reportService.exportRbacReport(ExportFormat.from(format), includeDeleted);
        return ResponseEntity.ok()
                .contentType(doc.mediaType())
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(doc.filename()).build().toString())
                .body(doc.content());
    }
}
