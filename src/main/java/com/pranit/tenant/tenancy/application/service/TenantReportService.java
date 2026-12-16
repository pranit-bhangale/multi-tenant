package com.pranit.tenant.tenancy.application.service;

import com.pranit.tenant.shared.infrastructure.export.ExportFormat;
import com.pranit.tenant.shared.infrastructure.export.ExportedDocument;
import com.pranit.tenant.tenancy.application.dto.TenantReportResponse;

/**
 * Platform-level analytical reporting service for tenant lifecycle telemetry and exports.
 */
public interface TenantReportService {

    TenantReportResponse getPlatformTenantReport(boolean includeDeleted);

    ExportedDocument exportPlatformTenantReport(ExportFormat format, boolean includeDeleted);
}
