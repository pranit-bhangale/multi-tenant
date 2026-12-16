package com.pranit.tenant.auth.application.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Builder;

/**
 * Request payload for authenticating either a tenant user (with {@code companyCode})
 * or the {@code PLATFORM_ADMIN} (without {@code companyCode}).
 */
@Builder
public record LoginRequest(
        String companyCode,

        @NotBlank(message = "Username is required")
        String username,

        @NotBlank(message = "Password is required")
        String password
) {
}
