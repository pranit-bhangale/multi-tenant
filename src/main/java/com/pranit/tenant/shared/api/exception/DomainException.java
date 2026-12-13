package com.pranit.tenant.shared.api.exception;

import lombok.Getter;

import java.util.Map;

/**
 * Sealed root of all domain-driven exceptions across application modules.
 *
 * <p>Being {@code sealed}, exhaustive pattern-matching {@code switch} expressions in
 * {@code GlobalExceptionHandler} guarantee that every domain exception maps deterministically
 * to an RFC 9457 {@link org.springframework.http.ProblemDetail}.</p>
 */
@Getter
public sealed abstract class DomainException extends RuntimeException permits
        TenantNotFoundException,
        DuplicateTenantException,
        InvalidTenantStateException,
        TenantContextMissingException,
        TenantSchemaResolutionException,
        TenantProvisioningException,
        UserNotFoundException,
        DuplicateUserException,
        RoleNotFoundException,
        PermissionNotFoundException,
        InvalidDomainRequestException,
        UnauthorizedAccessException,
        TokenExpiredDomainException,
        TokenReuseDetectedException,
        RateLimitExceededException {

    private final ErrorCode errorCode;
    private final Map<String, Object> metadata;

    protected DomainException(final ErrorCode errorCode, final String message) {
        this(errorCode, message, Map.of(), null);
    }

    protected DomainException(final ErrorCode errorCode, final String message, final Map<String, Object> metadata, final Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
        this.metadata = metadata == null ? Map.of() : Map.copyOf(metadata);
    }

    protected DomainException(final ErrorCode errorCode, final String message, final Map<String, Object> metadata) {
        this(errorCode, message, metadata, null);
    }
}
