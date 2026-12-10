package com.pranit.tenant.notification.api;

import lombok.Builder;

/**
 * Welcome notification payload sent when a tenant is approved and its schema + admin are provisioned.
 */
@Builder
public record TenantWelcomeEvent(
        String email,
        String companyName,
        String companyCode,
        String adminUsername,
        String loginLink,
        String registrationLink
) implements EmailEvent {
}
