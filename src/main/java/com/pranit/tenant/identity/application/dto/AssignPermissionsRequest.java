package com.pranit.tenant.identity.application.dto;

import com.pranit.tenant.identity.api.PermissionName;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;

import java.util.Set;

/**
 * Request payload for assigning permissions to a {@code Role} (never directly to a user).
 */
@Builder
public record AssignPermissionsRequest(
        @NotNull(message = "Permissions set must not be null")
        Set<PermissionName> permissions
) {
    public AssignPermissionsRequest {
        permissions = permissions == null ? Set.of() : Set.copyOf(permissions);
    }
}
