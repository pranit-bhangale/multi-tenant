package com.pranit.tenant.auth.application.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Builder;

/**
 * Request payload for tenant user registration (triggers welcome email only).
 */
@Builder
public record RegisterRequest(
        @NotBlank(message = "Company code is required")
        String companyCode,

        @NotBlank(message = "Username is required")
        @Size(min = 3, max = 100)
        String username,

        @NotBlank(message = "Email is required")
        @Email(message = "Email must be valid")
        String email,

        @NotBlank(message = "Password is required")
        @Size(min = 8, max = 128)
        String password
) {
}
