package com.pranit.tenant.shared.api.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * Stable machine-readable domain error codes included in RFC 9457 {@code ProblemDetail} responses.
 */
@Getter
public enum ErrorCode {

    TENANT_NOT_FOUND(HttpStatus.NOT_FOUND, "Tenant Not Found"),
    DUPLICATE_TENANT(HttpStatus.CONFLICT, "Duplicate Tenant"),
    INVALID_TENANT_STATE(HttpStatus.CONFLICT, "Invalid Tenant State"),
    TENANT_CONTEXT_MISSING(HttpStatus.BAD_REQUEST, "Tenant Context Missing"),
    TENANT_SCHEMA_RESOLUTION_FAILED(HttpStatus.BAD_REQUEST, "Tenant Schema Resolution Failed"),
    TENANT_PROVISIONING_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, "Tenant Provisioning Failed"),
    USER_NOT_FOUND(HttpStatus.NOT_FOUND, "User Not Found"),
    DUPLICATE_USER(HttpStatus.CONFLICT, "Duplicate User"),
    ROLE_NOT_FOUND(HttpStatus.NOT_FOUND, "Role Not Found"),
    PERMISSION_NOT_FOUND(HttpStatus.NOT_FOUND, "Permission Not Found"),
    INVALID_DOMAIN_REQUEST(HttpStatus.BAD_REQUEST, "Invalid Request"),
    UNAUTHORIZED_ACCESS(HttpStatus.UNAUTHORIZED, "Unauthorized"),
    TOKEN_EXPIRED(HttpStatus.UNAUTHORIZED, "Token Expired"),
    TOKEN_REUSE_DETECTED(HttpStatus.UNAUTHORIZED, "Refresh Token Reuse Detected"),
    RATE_LIMIT_EXCEEDED(HttpStatus.TOO_MANY_REQUESTS, "Too Many Requests");

    private final HttpStatus httpStatus;
    private final String title;

    ErrorCode(final HttpStatus httpStatus, final String title) {
        this.httpStatus = httpStatus;
        this.title = title;
    }
}
