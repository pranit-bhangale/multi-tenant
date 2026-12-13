package com.pranit.tenant.identity.application.service;

import com.pranit.tenant.identity.application.dto.TenantRbacReportResponse;
import com.pranit.tenant.shared.infrastructure.export.ExportFormat;
import com.pranit.tenant.shared.infrastructure.export.ExportedDocument;

import java.util.List;

/**
 * Analytical reporting service contract backed by jOOQ for complex multi-table tenant reports
 * and multi-format exports.
 */
public interface IdentityReportService {

    /**
     * Generates a complete RBAC distribution and effective permission matrix report
     * for the active tenant schema.
     */
    TenantRbacReportResponse getTenantRbacReport(boolean includeDeleted);

    /**
     * Returns the per-user aggregated roles and effective permission matrix for the active tenant.
     */
    List<TenantRbacReportResponse.UserAccessRow> getUsersAccessMatrix(boolean includeDeleted);

    /**
     * Exports the tenant RBAC report in CSV, JSON, or PDF format.
     */
    ExportedDocument exportRbacReport(ExportFormat format, boolean includeDeleted);
}
