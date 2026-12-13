package com.pranit.tenant.shared.infrastructure.export;

import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.Collectors;

/**
 * RFC 4180 CSV {@link ReportExportStrategy} with spreadsheet formula-injection neutralization.
 */
@Component
public final class CsvReportExportStrategy implements ReportExportStrategy {

    @Override
    public ExportFormat supports() {
        return ExportFormat.CSV;
    }

    @Override
    public byte[] render(final ExportReportData data) {
        final StringBuilder sb = new StringBuilder();
        sb.append(formatRow(data.headers())).append("\r\n");
        for (final List<String> row : data.rows()) {
            sb.append(formatRow(row)).append("\r\n");
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    private String formatRow(final List<String> cells) {
        return cells.stream()
                .map(this::sanitizeAndQuote)
                .collect(Collectors.joining(","));
    }

    private String sanitizeAndQuote(final String raw) {
        String value = raw == null ? "" : raw;
        if (!value.isEmpty()) {
            final char first = value.charAt(0);
            if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r') {
                value = "'" + value;
            }
        }
        final boolean needsQuoting = value.contains(",") || value.contains("\"")
                || value.contains("\n") || value.contains("\r");
        if (!needsQuoting) {
            return value;
        }
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }
}
