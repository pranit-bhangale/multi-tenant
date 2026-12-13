package com.pranit.tenant.shared.infrastructure.export;

import org.springframework.http.MediaType;

/**
 * Rendered binary report export ready for HTTP attachment download.
 */
public record ExportedDocument(
        byte[] content,
        MediaType mediaType,
        String filename
) {
}
