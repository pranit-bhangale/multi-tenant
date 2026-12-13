package com.pranit.tenant.shared.infrastructure.export;

import com.pranit.tenant.shared.api.exception.InvalidDomainRequestException;
import org.springframework.stereotype.Service;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Strategy router rendering {@link ExportReportData} into CSV, JSON, or PDF attachments.
 */
@Service
public final class ReportExportService {

    private final Map<ExportFormat, ReportExportStrategy> strategies = new EnumMap<>(ExportFormat.class);

    public ReportExportService(final List<ReportExportStrategy> strategyList) {
        strategyList.forEach(s -> strategies.put(s.supports(), s));
    }

    /**
     * Exports {@code data} using the strategy registered for {@code format}.
     */
    public ExportedDocument export(final ExportFormat format, final ExportReportData data) {
        final ReportExportStrategy strategy = strategies.get(format);
        if (strategy == null) {
            throw new InvalidDomainRequestException("No export strategy registered for format: " + format);
        }
        final byte[] bytes = strategy.render(data);
        final String safeBase = (data.baseFilename() == null || data.baseFilename().isBlank())
                ? "report" : data.baseFilename().replaceAll("[^a-zA-Z0-9._-]", "_");
        return new ExportedDocument(bytes, format.getMediaType(), safeBase + "." + format.getExtension());
    }
}
