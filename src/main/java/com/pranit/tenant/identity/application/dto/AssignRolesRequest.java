package com.pranit.tenant.identity.application.dto;

import com.pranit.tenant.identity.api.RoleName;
import jakarta.validation.constraints.NotEmpty;
import lombok.Builder;

import java.util.Set;

/**
 * Request payload for replacing the role set assigned to a user.
 */
@Builder
public record AssignRolesRequest(
        @NotEmpty(message = "At least one role must be specified")
        Set<RoleName> roles
) {
    public AssignRolesRequest {
        roles = roles == null ? Set.of() : Set.copyOf(roles);
    }
}
