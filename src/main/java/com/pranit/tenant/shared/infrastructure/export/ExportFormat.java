package com.pranit.tenant.shared.infrastructure.export;

import com.pranit.tenant.shared.api.exception.InvalidDomainRequestException;
import lombok.Getter;
import org.springframework.http.MediaType;

import java.util.Locale;

/**
 * Supported analytical report export formats.
 */
@Getter
public enum ExportFormat {

    CSV(MediaType.parseMediaType("text/csv; charset=UTF-8"), "csv"),
    JSON(MediaType.APPLICATION_JSON, "json"),
    PDF(MediaType.APPLICATION_PDF, "pdf");

    private final MediaType mediaType;
    private final String extension;

    ExportFormat(final MediaType mediaType, final String extension) {
        this.mediaType = mediaType;
        this.extension = extension;
    }

    /**
     * Parses a user-supplied format parameter case-insensitively, defaulting to {@link #CSV}
     * when blank.
     */
    public static ExportFormat from(final String raw) {
        if (raw == null || raw.isBlank()) {
            return CSV;
        }
        return switch (raw.trim().toUpperCase(Locale.ROOT)) {
            case "CSV" -> CSV;
            case "JSON" -> JSON;
            case "PDF" -> PDF;
            default -> throw new InvalidDomainRequestException(
                    "Unsupported export format '" + raw + "'. Supported formats: csv, json, pdf.");
        };
    }
}
