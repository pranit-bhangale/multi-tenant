package com.pranit.tenant.shared.api.dto;

import lombok.Builder;

import java.time.Instant;
import java.util.Objects;

/**
 * Generic immutable API envelope for REST responses wrapped in {@code ResponseEntity}.
 *
 * @param <T>       the type of the response payload
 * @param success   whether the operation succeeded
 * @param message   human-readable summary of the outcome
 * @param data      the typed payload (may be {@code null} for void responses)
 * @param timestamp UTC instant when the envelope was constructed
 */
@Builder
public record ApiResponse<T>(
        boolean success,
        String message,
        T data,
        Instant timestamp
) {

    /**
     * Compact constructor ensuring a non-null timestamp.
     */
    public ApiResponse {
        if (timestamp == null) timestamp = Instant.now();
    }

    /**
     * Creates a successful {@link ApiResponse} carrying a typed payload.
     *
     * @param data    response payload
     * @param message descriptive message
     * @param <T>     payload type
     * @return immutable {@link ApiResponse}
     */
    public static <T> ApiResponse<T> ok(final T data, final String message) {
        return ApiResponse.<T>builder()
                .success(true)
                .message(Objects.requireNonNullElse(message, "Success"))
                .data(data)
                .timestamp(Instant.now())
                .build();
    }

    /**
     * Creates a successful {@link ApiResponse} without a payload.
     *
     * @param message descriptive message
     * @return immutable {@link ApiResponse}
     */
    public static ApiResponse<Void> ok(final String message) {
        return ApiResponse.<Void>builder()
                .success(true)
                .message(Objects.requireNonNullElse(message, "Success"))
                .timestamp(Instant.now())
                .build();
    }
}
