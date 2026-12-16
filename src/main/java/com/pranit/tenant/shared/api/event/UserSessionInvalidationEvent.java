package com.pranit.tenant.shared.api.event;

import lombok.Builder;

import java.util.UUID;

/**
 * Domain event published after user access-affecting mutations (disable, soft delete,
 * hard delete, or role changes) so session stores revoke all active access and refresh tokens.
 *
 * @param tenantId   owning tenant identifier (nullable for platform scope)
 * @param userId     affected user identifier
 * @param schemaName PostgreSQL schema name owning the user's refresh tokens
 * @param reason     human-readable audit reason for revocation
 */
@Builder
public record UserSessionInvalidationEvent(
        UUID tenantId,
        UUID userId,
        String schemaName,
        String reason
) {
}
