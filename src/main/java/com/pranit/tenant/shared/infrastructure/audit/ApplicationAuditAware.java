package com.pranit.tenant.shared.infrastructure.audit;

import com.pranit.tenant.shared.api.model.CurrentUser;
import org.jspecify.annotations.NonNull;
import org.springframework.data.domain.AuditorAware;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.UUID;

/**
 * Resolves the current actor {@link UUID} for Spring Data JPA {@code @CreatedBy} / {@code @LastModifiedBy} auditing.
 *
 * <p>Uses {@link CurrentUser#userId()} when authenticated with {@code UserDetail}, falling back
 * to a deterministic system UUID during background provisioning or anonymous onboarding.</p>
 */
@Component("applicationAuditAware")
public final class ApplicationAuditAware implements AuditorAware<UUID> {

    private static final String SYSTEM_ACTOR_ID = "00000000-0000-0000-0000-000000000000";
    private static final UUID SYSTEM_ACTOR_UUID = UUID.fromString(SYSTEM_ACTOR_ID);

    @Override
    public @NonNull Optional<UUID> getCurrentAuditor() {
        final Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) return Optional.of(SYSTEM_ACTOR_UUID);
        if (authentication.getPrincipal() instanceof CurrentUser currentUser
                && currentUser.userId() != null) return Optional.of(currentUser.userId());
        try {
            return Optional.of(UUID.fromString(authentication.getName()));
        } catch (final IllegalArgumentException ignored) {
            return Optional.of(SYSTEM_ACTOR_UUID);
        }
    }
}
