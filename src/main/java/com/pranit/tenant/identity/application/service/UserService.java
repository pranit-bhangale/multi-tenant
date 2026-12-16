package com.pranit.tenant.identity.application.service;

import com.pranit.tenant.identity.application.dto.AssignRolesRequest;
import com.pranit.tenant.identity.application.dto.CreateUserRequest;
import com.pranit.tenant.identity.application.dto.UserResponse;
import com.pranit.tenant.shared.api.dto.PageResponse;

import java.util.UUID;

/**
 * Hibernate-backed CRUD service contract for tenant-scoped {@code User} management.
 */
public interface UserService {

    /**
     * Creates a new user inside the active tenant schema and assigns the requested roles.
     */
    UserResponse createUser(CreateUserRequest request);

    /**
     * Creates the initial {@code TENANT_ADMIN} user inside a newly provisioned tenant schema
     * using the already BCrypt-encoded password captured during tenant registration.
     */
    void createInitialTenantAdmin(String username, String email, String encodedPassword);

    /**
     * Retrieves a non-deleted user by ID (N+1 free).
     */
    UserResponse getUserById(UUID userId);

    /**
     * Returns paginated tenant users (N+1 free via two-step ID + EntityGraph hydration).
     */
    PageResponse<UserResponse> listUsers(int page, int size, boolean includeDeleted, String keyword);

    /**
     * Replaces the roles assigned to a tenant user.
     */
    UserResponse assignRoles(UUID userId, AssignRolesRequest request);

    /**
     * Enables or disables a non-deleted user.
     */
    UserResponse updateStatus(UUID userId, boolean enabled);

    /**
     * Soft-deletes a user ({@code deleted = true}, {@code enabled = false}).
     */
    void softDeleteUser(UUID userId);

    /**
     * Permanently deletes a user record and its {@code user_roles} links from the tenant schema.
     */
    void hardDeleteUser(UUID userId);
}
