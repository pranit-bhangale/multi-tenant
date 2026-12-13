package com.pranit.tenant.identity.controller;

import com.pranit.tenant.identity.api.RoleName;
import com.pranit.tenant.identity.application.dto.AssignPermissionsRequest;
import com.pranit.tenant.identity.application.dto.PermissionResponse;
import com.pranit.tenant.identity.application.dto.RoleResponse;
import com.pranit.tenant.identity.application.service.RoleService;
import com.pranit.tenant.shared.api.dto.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Tenant-scoped REST controller for inspecting constant roles/permissions and assigning
 * permissions to roles inside the active tenant schema.
 */
@RestController
@RequestMapping("/api/roles")
@RequiredArgsConstructor
@Tag(name = "Roles & Permissions", description = "Tenant-schema roles and role-bound permissions")
public final class RoleController {

    private final RoleService roleService;

    /**
     * Lists all constant roles in the active tenant schema with eagerly fetched permissions.
     */
    @Operation(summary = "List tenant roles with permissions")
    @GetMapping(version = "v1")
    @PreAuthorize("hasAuthority('PERM_ROLE_READ')")
    public ResponseEntity<ApiResponse<List<RoleResponse>>> listRoles() {
        return ResponseEntity.ok(ApiResponse.ok(roleService.listRoles(), "Roles retrieved."));
    }

    /**
     * Lists all constant permissions available in the active tenant schema.
     */
    @Operation(summary = "List tenant permissions")
    @GetMapping(value = "/permissions", version = "v1")
    @PreAuthorize("hasAuthority('PERM_ROLE_READ')")
    public ResponseEntity<ApiResponse<List<PermissionResponse>>> listPermissions() {
        return ResponseEntity.ok(ApiResponse.ok(roleService.listPermissions(), "Permissions retrieved."));
    }

    /**
     * Replaces the permissions assigned to the specified constant {@link RoleName}.
     */
    @Operation(summary = "Assign permissions to a tenant role")
    @PutMapping(value = "/{roleName}/permissions", version = "v1")
    @PreAuthorize("hasAuthority('PERM_ROLE_MANAGE')")
    public ResponseEntity<ApiResponse<RoleResponse>> assignPermissions(
            @PathVariable final RoleName roleName,
            @Valid @RequestBody final AssignPermissionsRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                roleService.assignPermissionsToRole(roleName, request),
                "Role permissions updated."));
    }
}
