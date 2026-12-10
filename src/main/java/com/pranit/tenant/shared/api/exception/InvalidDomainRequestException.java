package com.pranit.tenant.shared.api.exception;

/**
 * Thrown when domain-level invariants or input rules fail outside Bean Validation.
 */
public final class InvalidDomainRequestException extends DomainException {

    public InvalidDomainRequestException(final String message) {
        super(ErrorCode.INVALID_DOMAIN_REQUEST, message);
    }
}
