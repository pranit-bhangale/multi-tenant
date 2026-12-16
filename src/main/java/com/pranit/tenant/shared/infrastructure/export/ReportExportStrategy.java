package com.pranit.tenant.shared.infrastructure.export;

/**
 * Strategy interface for rendering {@link ExportReportData} into a target file format.
 */
public interface ReportExportStrategy {

    ExportFormat supports();

    byte[] render(ExportReportData data);
}
