package com.pranit.tenant.identity.controller;

import com.pranit.tenant.identity.application.dto.AssignRolesRequest;
import com.pranit.tenant.identity.application.dto.CreateUserRequest;
import com.pranit.tenant.identity.application.dto.UserResponse;
import com.pranit.tenant.identity.application.service.UserService;
import com.pranit.tenant.shared.api.dto.ApiResponse;
import com.pranit.tenant.shared.api.dto.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Tenant-scoped REST controller for Hibernate ORM {@code User} CRUD, role assignment,
 * soft deletion, and permanent hard deletion.
 *
 * <p>Requires {@code X-Tenant-Id} or {@code X-Company-Code} header to route into the
 * caller's isolated tenant schema, plus {@code X-API-Version: v1}.</p>
 */
@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
@Validated
@Tag(name = "Users", description = "Tenant-scoped user CRUD, role assignment, soft & hard delete")
public final class UserController {

    private final UserService userService;

    /**
     * Creates a user inside the active tenant schema and assigns the specified constant roles.
     */
    @Operation(summary = "Create tenant user")
    @PostMapping(version = "v1")
    @PreAuthorize("hasAuthority('PERM_USER_CREATE')")
    public ResponseEntity<ApiResponse<UserResponse>> create(
            @Valid @RequestBody final CreateUserRequest request
    ) {
        final UserResponse created = userService.createUser(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(created, "User created."));
    }

    /**
     * Retrieves an active user with roles and role-derived permissions (N+1 free).
     */
    @Operation(summary = "Get user by ID")
    @GetMapping(value = "/{userId}", version = "v1")
    @PreAuthorize("hasAuthority('PERM_USER_READ')")
    public ResponseEntity<ApiResponse<UserResponse>> getById(@PathVariable final UUID userId) {
        return ResponseEntity.ok(ApiResponse.ok(userService.getUserById(userId), "User retrieved."));
    }

    /**
     * Lists tenant users with pagination (N+1 free).
     */
    @Operation(summary = "List tenant users")
    @GetMapping(version = "v1")
    @PreAuthorize("hasAuthority('PERM_USER_READ')")
    public ResponseEntity<ApiResponse<PageResponse<UserResponse>>> list(
            @RequestParam(defaultValue = "0") @Min(0) final int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) final int size,
            @RequestParam(defaultValue = "false") final boolean includeDeleted,
            @RequestParam(required = false) final String keyword
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                userService.listUsers(page, size, includeDeleted, keyword), "Users retrieved."));
    }

    /**
     * Assigns constant roles to a tenant user.
     */
    @Operation(summary = "Assign roles to user")
    @PutMapping(value = "/{userId}/roles", version = "v1")
    @PreAuthorize("hasAuthority('PERM_USER_UPDATE')")
    public ResponseEntity<ApiResponse<UserResponse>> assignRoles(
            @PathVariable final UUID userId,
            @Valid @RequestBody final AssignRolesRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                userService.assignRoles(userId, request), "User roles updated."));
    }

    /**
     * Enables or disables a user inside the active tenant schema.
     */
    @Operation(summary = "Enable or disable user")
    @PatchMapping(value = "/{userId}/status", version = "v1")
    @PreAuthorize("hasAuthority('PERM_USER_UPDATE')")
    public ResponseEntity<ApiResponse<UserResponse>> updateStatus(
            @PathVariable final UUID userId,
            @RequestParam final boolean enabled
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                userService.updateStatus(userId, enabled), "User status updated."));
    }

    /**
     * Soft-deletes a user ({@code deleted = true}, {@code enabled = false}).
     */
    @Operation(summary = "Soft delete user")
    @DeleteMapping(value = "/{userId}", version = "v1")
    @PreAuthorize("hasAuthority('PERM_USER_DELETE')")
    public ResponseEntity<ApiResponse<Void>> softDelete(@PathVariable final UUID userId) {
        userService.softDeleteUser(userId);
        return ResponseEntity.ok(ApiResponse.ok("User soft-deleted."));
    }

    /**
     * Permanently hard-deletes a user record from the active tenant schema.
     */
    @Operation(summary = "Hard delete user permanently")
    @DeleteMapping(value = "/{userId}/hard", version = "v1")
    @PreAuthorize("hasAuthority('PERM_USER_HARD_DELETE')")
    public ResponseEntity<Void> hardDelete(@PathVariable final UUID userId) {
        userService.hardDeleteUser(userId);
        return ResponseEntity.noContent().build();
    }
}
