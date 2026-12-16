package com.pranit.tenant.notification.api;

import java.util.concurrent.CompletableFuture;

/**
 * Public SOLID router contract dispatching typed {@link EmailEvent} notifications
 * asynchronously on Java 25 virtual threads.
 */
public interface EmailRouter {

    CompletableFuture<Void> sendAsync(EmailEvent event, EmailPurpose purpose);

    void send(EmailEvent event, EmailPurpose purpose);

    /**
     * Builds the client login URL pre-populated with the tenant's {@code companyCode}.
     */
    String buildLoginLink(String companyCode);

    /**
     * Builds the client self-registration URL pre-populated with the tenant's {@code companyCode}.
     */
    String buildRegistrationLink(String companyCode);
}
