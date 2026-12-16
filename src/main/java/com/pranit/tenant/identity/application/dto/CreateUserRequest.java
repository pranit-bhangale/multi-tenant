package com.pranit.tenant.identity.application.dto;

import com.pranit.tenant.identity.api.RoleName;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.Builder;

import java.util.Set;

/**
 * Request payload for creating a tenant user with one or more assigned constant roles.
 */
@Builder
public record CreateUserRequest(
        @NotBlank(message = "Username is required")
        @Size(min = 3, max = 100)
        String username,

        @NotBlank(message = "Email is required")
        @Email(message = "Email must be valid")
        String email,

        @NotBlank(message = "Password is required")
        @Size(min = 8, max = 128)
        String password,

        @NotEmpty(message = "At least one role must be assigned")
        Set<RoleName> roles
) {
    public CreateUserRequest {
        roles = roles == null ? Set.of() : Set.copyOf(roles);
    }
}
