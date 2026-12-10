package com.pranit.tenant.notification.api;

import lombok.Builder;

/**
 * Welcome notification payload sent when a new user registers inside an approved tenant.
 */
@Builder
public record UserWelcomeEvent(
        String email,
        String username,
        String companyCode,
        String loginLink
) implements EmailEvent {
}
