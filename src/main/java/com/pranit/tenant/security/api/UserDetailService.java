package com.pranit.tenant.security.api;

import org.springframework.security.core.userdetails.UserDetailsService;

import java.util.UUID;

/**
 * Public user-details loading contract exposed by {@code security::api}.
 */
public interface UserDetailService extends UserDetailsService {

    /**
     * Loads an active {@link UserDetail} by user UUID inside the active {@code TenantContext}.
     *
     * @param userId user identifier
     * @return hydrated {@link UserDetail}
     */
    UserDetail loadUserById(UUID userId);
}
