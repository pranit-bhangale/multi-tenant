package com.pranit.tenant.notification.api;

/**
 * Sealed root of immutable welcome email notification payloads.
 */
public sealed interface EmailEvent permits UserWelcomeEvent, TenantWelcomeEvent {

    String email();

    String companyCode();
}
