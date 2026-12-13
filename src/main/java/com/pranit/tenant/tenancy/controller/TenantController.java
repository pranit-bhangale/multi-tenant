package com.pranit.tenant.tenancy.controller;

import com.pranit.tenant.shared.api.dto.ApiResponse;
import com.pranit.tenant.shared.api.dto.PageResponse;
import com.pranit.tenant.shared.infrastructure.export.ExportFormat;
import com.pranit.tenant.shared.infrastructure.export.ExportedDocument;
import com.pranit.tenant.tenancy.api.TenantProvisioningStream;
import com.pranit.tenant.tenancy.application.dto.TenantRegisterRequest;
import com.pranit.tenant.tenancy.application.dto.TenantReportResponse;
import com.pranit.tenant.tenancy.application.dto.TenantResponse;
import com.pranit.tenant.tenancy.application.service.TenantReportService;
import com.pranit.tenant.tenancy.application.service.TenantService;
import com.pranit.tenant.tenancy.internal.domain.entity.TenantStatus;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.UUID;

/**
 * REST and Server-Sent Events (SSE) controller for tenant registration, schema provisioning,
 * lifecycle transitions, platform jOOQ reports/exports, and real-time onboarding progress streaming.
 */
@RestController
@RequestMapping("/api/tenants")
@RequiredArgsConstructor
@Validated
@Tag(name = "Tenants", description = "Platform tenant onboarding, schema provisioning, jOOQ reports, and SSE events")
public final class TenantController {

    private final TenantService tenantService;
    private final TenantReportService tenantReportService;
    private final TenantProvisioningStream provisioningStream;

    @Operation(summary = "Register a new tenant organization")
    @PostMapping(value = "/register", version = "v1")
    public ResponseEntity<ApiResponse<TenantResponse>> register(@Valid @RequestBody final TenantRegisterRequest request) {
        final TenantResponse created = tenantService.registerTenant(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(created, "Tenant registered in PENDING state."));
    }

    @Operation(summary = "Approve pending tenant and start asynchronous schema provisioning")
    @PostMapping(value = "/{tenantId}/approve", version = "v1")
    @PreAuthorize("hasRole('PLATFORM_ADMIN')")
    public ResponseEntity<ApiResponse<TenantResponse>> approve(@PathVariable final UUID tenantId) {
        final TenantResponse response = tenantService.approveTenant(tenantId);
        return ResponseEntity.accepted()
                .body(ApiResponse.ok(response, "Tenant provisioning initiated."));
    }

    @Operation(summary = "Activate tenant")
    @PatchMapping(value = "/{tenantId}/activate", version = "v1")
    @PreAuthorize("hasRole('PLATFORM_ADMIN')")
    public ResponseEntity<ApiResponse<TenantResponse>> activate(@PathVariable final UUID tenantId) {
        return ResponseEntity.ok(ApiResponse.ok(
                tenantService.activateTenant(tenantId), "Tenant activated."));
    }

    @Operation(summary = "Deactivate tenant")
    @PatchMapping(value = "/{tenantId}/deactivate", version = "v1")
    @PreAuthorize("hasRole('PLATFORM_ADMIN')")
    public ResponseEntity<ApiResponse<TenantResponse>> deactivate(@PathVariable final UUID tenantId) {
        return ResponseEntity.ok(ApiResponse.ok(
                tenantService.deactivateTenant(tenantId), "Tenant deactivated."));
    }

    @Operation(summary = "Suspend tenant")
    @PatchMapping(value = "/{tenantId}/suspend", version = "v1")
    @PreAuthorize("hasRole('PLATFORM_ADMIN')")
    public ResponseEntity<ApiResponse<TenantResponse>> suspend(@PathVariable final UUID tenantId) {
        return ResponseEntity.ok(ApiResponse.ok(
                tenantService.suspendTenant(tenantId), "Tenant suspended."));
    }

    @Operation(summary = "List registered tenants")
    @GetMapping(version = "v1")
    @PreAuthorize("hasRole('PLATFORM_ADMIN')")
    public ResponseEntity<ApiResponse<PageResponse<TenantResponse>>> findAll(
            @RequestParam(defaultValue = "0") @Min(0) final int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) final int size,
            @RequestParam(required = false) final String keyword,
            @RequestParam(required = false) final TenantStatus status,
            @RequestParam(defaultValue = "createdAt") final String sortBy,
            @RequestParam(defaultValue = "DESC") final String sortDirection
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                tenantService.findAllTenants(page, size, keyword, status, sortBy, sortDirection),
                "Tenants retrieved."));
    }

    @Operation(summary = "Generate platform-wide tenant governance report via jOOQ")
    @GetMapping(value = "/report", version = "v1")
    @PreAuthorize("hasRole('PLATFORM_ADMIN')")
    public ResponseEntity<ApiResponse<TenantReportResponse>> getPlatformReport(
            @RequestParam(defaultValue = "false") final boolean includeDeleted
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                tenantReportService.getPlatformTenantReport(includeDeleted),
                "Platform tenant report generated."));
    }

    @Operation(summary = "Export platform tenant governance report as CSV, JSON, or PDF")
    @GetMapping(value = "/report/export", version = "v1")
    @PreAuthorize("hasRole('PLATFORM_ADMIN')")
    public ResponseEntity<byte[]> exportPlatformReport(
            @RequestParam(defaultValue = "csv") final String format,
            @RequestParam(defaultValue = "false") final boolean includeDeleted
    ) {
        final ExportedDocument doc = tenantReportService.exportPlatformTenantReport(
                ExportFormat.from(format), includeDeleted);
        return ResponseEntity.ok()
                .contentType(doc.mediaType())
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(doc.filename()).build().toString())
                .body(doc.content());
    }

    @Operation(summary = "Get active tenant from current context")
    @GetMapping(value = "/me", version = "v1")
    public ResponseEntity<ApiResponse<TenantResponse>> getCurrentTenant() {
        return ResponseEntity.ok(ApiResponse.ok(
                tenantService.getCurrentTenant(), "Current tenant resolved."));
    }

    @Operation(summary = "Subscribe to SSE provisioning events for a tenant")
    @GetMapping(value = "/{tenantId}/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE, version = "v1")
    public ResponseEntity<SseEmitter> streamTenantEvents(@PathVariable final UUID tenantId) {
        return ResponseEntity.ok(provisioningStream.subscribe(tenantId));
    }

    @Operation(summary = "Subscribe to SSE provisioning events for all tenants")
    @GetMapping(value = "/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE, version = "v1")
    @PreAuthorize("hasRole('PLATFORM_ADMIN')")
    public ResponseEntity<SseEmitter> streamAllEvents() {
        return ResponseEntity.ok(provisioningStream.subscribeAll());
    }
}
