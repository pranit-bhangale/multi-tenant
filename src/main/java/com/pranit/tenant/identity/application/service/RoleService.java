package com.pranit.tenant.identity.application.service;

import com.pranit.tenant.identity.api.RoleName;
import com.pranit.tenant.identity.application.dto.AssignPermissionsRequest;
import com.pranit.tenant.identity.application.dto.PermissionResponse;
import com.pranit.tenant.identity.application.dto.RoleResponse;

import java.util.List;

/**
 * Hibernate-backed service contract for tenant-scoped {@code Role} and {@code Permission} management.
 *
 * <p>Roles and permissions reside exclusively inside each tenant's schema (never in {@code public}
 * or {@code platform}), and permissions are assigned only to {@code Role}s.</p>
 */
public interface RoleService {

    /**
     * Lists all constant roles in the active tenant schema along with their assigned permissions.
     */
    List<RoleResponse> listRoles();

    /**
     * Lists all constant permissions available in the active tenant schema.
     */
    List<PermissionResponse> listPermissions();

    /**
     * Replaces the permission set assigned to a given {@link RoleName} inside the active tenant schema.
     */
    RoleResponse assignPermissionsToRole(RoleName roleName, AssignPermissionsRequest request);

    /**
     * Ensures all constant {@link RoleName} and {@link com.pranit.tenant.identity.api.PermissionName}
     * definitions exist in the active tenant schema (idempotent safeguard).
     */
    void ensureDefaultRolesAndPermissions();
}
