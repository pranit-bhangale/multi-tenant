package com.pranit.tenant.shared.infrastructure.export;

import lombok.Builder;

import java.util.List;
import java.util.Map;

/**
 * Normalized tabular and structured representation of an analytical report ready for
 * CSV, JSON, or PDF export.
 */
@Builder
public record ExportReportData(
        String title,
        String subtitle,
        Map<String, String> summaryMetrics,
        List<String> headers,
        List<List<String>> rows,
        Object rawPayload,
        String baseFilename
) {
    public ExportReportData {
        summaryMetrics = summaryMetrics == null ? Map.of() : Map.copyOf(summaryMetrics);
        headers = headers == null ? List.of() : List.copyOf(headers);
        rows = rows == null ? List.of() : rows.stream().map(List::copyOf).toList();
    }
}
