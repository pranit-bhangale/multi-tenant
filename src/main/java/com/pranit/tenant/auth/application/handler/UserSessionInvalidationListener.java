package com.pranit.tenant.auth.application.handler;

import com.pranit.tenant.auth.application.service.impl.AuthServiceImpl;
import com.pranit.tenant.shared.api.event.UserSessionInvalidationEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Listens for {@link UserSessionInvalidationEvent} published by the {@code identity} module
 * and revokes all active access (Redis) and refresh (PostgreSQL) tokens for the affected user.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public final class UserSessionInvalidationListener {

    private final AuthServiceImpl authService;

    @EventListener
    public void onUserSessionInvalidation(final UserSessionInvalidationEvent event) {
        log.info("Revoking all active sessions for userId={}, tenantId={} ({})",
                event.userId(), event.tenantId(), event.reason());
        authService.revokeAllUserSessionsAsync(event.tenantId(), event.schemaName(), event.userId());
    }
}
