package com.pranit.tenant.shared.infrastructure.export;

import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;

/**
 * Pretty-printed JSON {@link ReportExportStrategy} preserving full structured report payloads.
 */
@Component
public final class JsonReportExportStrategy implements ReportExportStrategy {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Override
    public ExportFormat supports() {
        return ExportFormat.JSON;
    }

    @Override
    public byte[] render(final ExportReportData data) {
        final Object payload = data.rawPayload() != null ? data.rawPayload() : data;
        return JSON.writerWithDefaultPrettyPrinter()
                .writeValueAsString(payload)
                .getBytes(StandardCharsets.UTF_8);
    }
}
