package com.pranit.tenant.tenancy.application.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Builder;

/**
 * Request payload for registering a new tenant organization and its initial administrator.
 *
 * @param companyName   human-readable organization name
 * @param companyCode   lowercase alphanumeric/underscore slug used to derive {@code tenant_<companyCode>}
 * @param email         organization contact email
 * @param adminUsername initial administrator username to migrate into the tenant schema upon approval
 * @param adminEmail    initial administrator email
 * @param adminPassword raw administrator password (BCrypt-encoded prior to persistence)
 */
@Builder
public record TenantRegisterRequest(
        @NotBlank(message = "Company name is required")
        @Size(max = 255)
        String companyName,

        @NotBlank(message = "Company code is required")
        @Pattern(
                regexp = "^[a-z0-9_]{2,50}$",
                message = "Company code must be 2-50 lowercase letters, digits, or underscores"
        )
        String companyCode,

        @NotBlank(message = "Organization email is required")
        @Email(message = "Organization email must be valid")
        String email,

        @NotBlank(message = "Admin username is required")
        @Size(min = 3, max = 100)
        String adminUsername,

        @NotBlank(message = "Admin email is required")
        @Email(message = "Admin email must be valid")
        String adminEmail,

        @NotBlank(message = "Admin password is required")
        @Size(min = 8, max = 128)
        String adminPassword
) {
}
