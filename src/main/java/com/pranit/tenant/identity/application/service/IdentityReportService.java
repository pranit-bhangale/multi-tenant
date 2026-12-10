package com.pranit.tenant.identity.application.service;

import com.pranit.tenant.identity.application.dto.TenantRbacReportResponse;

import java.util.List;

/**
 * Analytical reporting service contract backed by jOOQ for complex multi-table tenant reports.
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
}
