package com.pranit.tenant.shared.api.event;

import lombok.Builder;

import java.util.UUID;

/**
 * Domain event published after a tenant's PostgreSQL schema and Flyway migrations commit.
 * Consumed by the identity module to verify seeded roles/permissions and create the initial
 * tenant administrator inside the newly provisioned tenant schema.
 *
 * @param tenantId      unique tenant identifier
 * @param companyCode   normalized tenant company code
 * @param schemaName    provisioned PostgreSQL schema name
 * @param adminUsername initial tenant administrator username
 * @param adminEmail    initial tenant administrator email
 * @param adminPassword BCrypt-encoded initial administrator password
 */
@Builder
public record TenantApprovedEvent(
        UUID tenantId,
        String companyCode,
        String schemaName,
        String adminUsername,
        String adminEmail,
        String adminPassword
) {
}
