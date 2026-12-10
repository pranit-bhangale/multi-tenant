package com.pranit.tenant.tenancy.application.dto;

import com.pranit.tenant.tenancy.internal.domain.entity.TenantStatus;
import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

/**
 * Immutable API representation of a registered tenant organization, including client
 * login and self-registration links once approved.
 */
@Builder
public record TenantResponse(
        UUID tenantId,
        String companyName,
        String companyCode,
        String schemaName,
        String email,
        TenantStatus status,
        String adminUsername,
        String adminEmail,
        String loginLink,
        String registrationLink,
        Long version,
        Instant createdAt,
        Instant updatedAt
) {
}
