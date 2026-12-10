package com.pranit.tenant.identity.api;

import java.util.Optional;
import java.util.UUID;

/**
 * Cross-module contract allowing {@code security} and {@code auth} to load schema-scoped
 * user credentials, register tenant users, and seed the default platform administrator
 * without coupling to {@code identity.internal}.
 */
public interface UserAuthGateway {

    /**
     * Loads a non-deleted user with eagerly fetched roles and role-bound permissions in one query.
     */
    Optional<UserCredentialView> findForAuthenticationByUsername(String username);

    /**
     * Loads a non-deleted user by ID with eagerly fetched roles and permissions for refresh rotation.
     */
    Optional<UserCredentialView> findForAuthenticationById(UUID userId);

    /**
     * Registers a new standard {@code USER} inside the active tenant schema.
     */
    UserSummary registerStandardUser(String username, String email, String rawPassword);

    /**
     * Ensures the default {@code PLATFORM_ADMIN} account exists inside the {@code platform} schema.
     */
    void ensurePlatformAdminExists(String username, String email, String rawPassword);
}
