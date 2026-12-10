package com.pranit.tenant.shared.infrastructure.exception;

import com.pranit.tenant.shared.api.exception.DomainException;
import com.pranit.tenant.shared.api.exception.DuplicateTenantException;
import com.pranit.tenant.shared.api.exception.DuplicateUserException;
import com.pranit.tenant.shared.api.exception.InvalidDomainRequestException;
import com.pranit.tenant.shared.api.exception.InvalidTenantStateException;
import com.pranit.tenant.shared.api.exception.PermissionNotFoundException;
import com.pranit.tenant.shared.api.exception.RoleNotFoundException;
import com.pranit.tenant.shared.api.exception.TenantContextMissingException;
import com.pranit.tenant.shared.api.exception.TenantNotFoundException;
import com.pranit.tenant.shared.api.exception.TenantProvisioningException;
import com.pranit.tenant.shared.api.exception.TenantSchemaResolutionException;
import com.pranit.tenant.shared.api.exception.TokenExpiredDomainException;
import com.pranit.tenant.shared.api.exception.TokenReuseDetectedException;
import com.pranit.tenant.shared.api.exception.UnauthorizedAccessException;
import com.pranit.tenant.shared.api.exception.UserNotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.time.Instant;
import java.util.Map;

/**
 * Factory creating standardized RFC 9457 {@link ProblemDetail} payloads (Single Responsibility).
 */
@Component
public final class ProblemDetailFactory {

    private static final String PROBLEM_TYPE_BASE = "urn:pranit:multi-tenant:problem:";

    /**
     * Builds a {@link ProblemDetail} from the sealed {@link DomainException} hierarchy
     * using exhaustive Java 25 pattern matching.
     */
    public ProblemDetail fromDomainException(
            final DomainException exception,
            final HttpServletRequest request
    ) {
        final String category = switch (exception) {
            case TenantNotFoundException e -> "tenant-not-found";
            case DuplicateTenantException e -> "duplicate-tenant";
            case InvalidTenantStateException e -> "invalid-tenant-state";
            case TenantContextMissingException e -> "tenant-context-missing";
            case TenantSchemaResolutionException e -> "tenant-schema-resolution";
            case TenantProvisioningException e -> "tenant-provisioning";
            case UserNotFoundException e -> "user-not-found";
            case DuplicateUserException e -> "duplicate-user";
            case RoleNotFoundException e -> "role-not-found";
            case PermissionNotFoundException e -> "permission-not-found";
            case InvalidDomainRequestException e -> "invalid-domain-request";
            case UnauthorizedAccessException e -> "unauthorized-access";
            case TokenExpiredDomainException e -> "token-expired";
            case TokenReuseDetectedException e -> "token-reuse-detected";
        };

        final var errorCode = exception.getErrorCode();
        final ProblemDetail problem = create(
                errorCode.getHttpStatus(),
                errorCode.getTitle(),
                exception.getMessage(),
                category,
                errorCode.name(),
                request
        );
        if (!exception.getMetadata().isEmpty()) {
            problem.setProperty("metadata", exception.getMetadata());
        }
        return problem;
    }

    /**
     * Builds a {@link ProblemDetail} carrying field/parameter constraint violations.
     */
    public ProblemDetail withViolations(
            final HttpStatus status,
            final String title,
            final String detail,
            final String typeSuffix,
            final String errorCode,
            final Map<String, String> violations,
            final HttpServletRequest request
    ) {
        final ProblemDetail problem = create(status, title, detail, typeSuffix, errorCode, request);
        problem.setProperty("violations", violations);
        return problem;
    }

    /**
     * Builds a standard {@link ProblemDetail} response with consistent {@code type},
     * {@code instance}, {@code errorCode}, and UTC {@code timestamp}.
     */
    public ProblemDetail create(
            final HttpStatus status,
            final String title,
            final String detail,
            final String typeSuffix,
            final String errorCode,
            final HttpServletRequest request
    ) {
        final ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        problem.setType(URI.create(PROBLEM_TYPE_BASE + typeSuffix));
        problem.setInstance(URI.create(request.getRequestURI()));
        problem.setProperty("errorCode", errorCode);
        problem.setProperty("timestamp", Instant.now());
        return problem;
    }
}
