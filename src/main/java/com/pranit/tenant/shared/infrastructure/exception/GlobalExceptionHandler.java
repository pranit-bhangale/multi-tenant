package com.pranit.tenant.shared.infrastructure.exception;

import com.pranit.tenant.shared.api.exception.DomainException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.net.URI;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Global exception handler translating all domain, validation, persistence, security, and
 * unexpected exceptions into RFC 9457 {@link ProblemDetail} payloads via {@link ProblemDetailFactory}.
 */
@Slf4j
@RestControllerAdvice
@RequiredArgsConstructor
public final class GlobalExceptionHandler {

    private final ProblemDetailFactory problemDetailFactory;

    @ExceptionHandler(DomainException.class)
    public ResponseEntity<ProblemDetail> handleDomainException(
            final DomainException exception,
            final HttpServletRequest request
    ) {
        final var errorCode = exception.getErrorCode();
        if (errorCode.getHttpStatus().is5xxServerError()) {
            log.error("Domain error [{}]: {}", errorCode.name(), exception.getMessage(), exception);
        } else {
            log.warn("Domain error [{}]: {}", errorCode.name(), exception.getMessage());
        }
        final ProblemDetail problem = problemDetailFactory.fromDomainException(exception, request);
        return ResponseEntity.status(errorCode.getHttpStatus()).body(problem);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemDetail> handleMethodArgumentNotValid(
            final MethodArgumentNotValidException exception,
            final HttpServletRequest request
    ) {
        final Map<String, String> violations = new LinkedHashMap<>();
        for (final FieldError error : exception.getBindingResult().getFieldErrors()) {
            violations.put(error.getField(), error.getDefaultMessage());
        }
        final ProblemDetail problem = problemDetailFactory.withViolations(
                HttpStatus.BAD_REQUEST,
                "Validation Failed",
                "Request payload failed validation constraints.",
                "validation-error",
                "VALIDATION_ERROR",
                violations,
                request
        );
        return ResponseEntity.badRequest().body(problem);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ProblemDetail> handleConstraintViolation(
            final ConstraintViolationException exception,
            final HttpServletRequest request
    ) {
        final Map<String, String> violations = new LinkedHashMap<>();
        exception.getConstraintViolations().forEach(v ->
                violations.put(v.getPropertyPath().toString(), v.getMessage()));
        final ProblemDetail problem = problemDetailFactory.withViolations(
                HttpStatus.BAD_REQUEST,
                "Constraint Violation",
                "One or more request parameters failed constraint validation.",
                "constraint-violation",
                "CONSTRAINT_VIOLATION",
                violations,
                request
        );
        return ResponseEntity.badRequest().body(problem);
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ProblemDetail> handleHandlerMethodValidation(
            final HandlerMethodValidationException exception,
            final HttpServletRequest request
    ) {
        final ProblemDetail problem = problemDetailFactory.create(
                HttpStatus.BAD_REQUEST,
                "Method Validation Failed",
                exception.getReason(),
                "method-validation-error",
                "METHOD_VALIDATION_ERROR",
                request
        );
        return ResponseEntity.badRequest().body(problem);
    }

    @ExceptionHandler({
            MissingRequestHeaderException.class,
            MethodArgumentTypeMismatchException.class,
            HttpMessageNotReadableException.class
    })
    public ResponseEntity<ProblemDetail> handleBadRequest(
            final Exception exception,
            final HttpServletRequest request
    ) {
        final ProblemDetail problem = problemDetailFactory.create(
                HttpStatus.BAD_REQUEST,
                "Malformed Request",
                exception.getMessage(),
                "malformed-request",
                "MALFORMED_REQUEST",
                request
        );
        return ResponseEntity.badRequest().body(problem);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ProblemDetail> handleDataIntegrityViolation(
            final DataIntegrityViolationException exception,
            final HttpServletRequest request
    ) {
        log.warn("Data integrity violation on {}: {}",
                request.getRequestURI(), exception.getMostSpecificCause().getMessage());
        final ProblemDetail problem = problemDetailFactory.create(
                HttpStatus.CONFLICT,
                "Data Integrity Conflict",
                "The operation conflicts with an existing record or database constraint.",
                "data-integrity-conflict",
                "DATA_INTEGRITY_VIOLATION",
                request
        );
        return ResponseEntity.status(HttpStatus.CONFLICT).body(problem);
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ResponseEntity<ProblemDetail> handleOptimisticLock(
            final OptimisticLockingFailureException exception,
            final HttpServletRequest request
    ) {
        log.warn("Optimistic lock conflict on {}: {}", request.getRequestURI(), exception.getMessage());
        final ProblemDetail problem = problemDetailFactory.create(
                HttpStatus.CONFLICT,
                "Concurrent Modification Conflict",
                "The record was modified by another transaction. Refresh and retry.",
                "optimistic-lock-conflict",
                "OPTIMISTIC_LOCK_CONFLICT",
                request
        );
        return ResponseEntity.status(HttpStatus.CONFLICT).body(problem);
    }

    @ExceptionHandler({AuthenticationException.class, AccessDeniedException.class})
    public ResponseEntity<ProblemDetail> handleSecurityException(
            final Exception exception,
            final HttpServletRequest request
    ) {
        final HttpStatus status = exception instanceof AuthenticationException
                ? HttpStatus.UNAUTHORIZED
                : HttpStatus.FORBIDDEN;
        final ProblemDetail problem = problemDetailFactory.create(
                status,
                status.getReasonPhrase(),
                exception.getMessage(),
                "security-error",
                status == HttpStatus.UNAUTHORIZED ? "UNAUTHORIZED" : "FORBIDDEN",
                request
        );
        return ResponseEntity.status(status).body(problem);
    }

    @ExceptionHandler({NoResourceFoundException.class, ErrorResponseException.class})
    public ResponseEntity<ProblemDetail> handleSpringErrorResponse(
            final ErrorResponseException exception,
            final HttpServletRequest request
    ) {
        final HttpStatus status = HttpStatus.valueOf(exception.getStatusCode().value());
        final ProblemDetail problem = exception.getBody();
        problem.setInstance(URI.create(request.getRequestURI()));
        problem.setProperty("timestamp", Instant.now());
        return ResponseEntity.status(status).body(problem);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> handleUnexpected(
            final Exception exception,
            final HttpServletRequest request
    ) {
        log.error("Unhandled exception on {} {}", request.getMethod(), request.getRequestURI(), exception);
        final ProblemDetail problem = problemDetailFactory.create(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Internal Server Error",
                "An unexpected internal error occurred.",
                "internal-error",
                "INTERNAL_ERROR",
                request
        );
        return ResponseEntity.internalServerError().body(problem);
    }
}
