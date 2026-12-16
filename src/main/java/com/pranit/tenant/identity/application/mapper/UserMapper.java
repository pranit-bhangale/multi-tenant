package com.pranit.tenant.identity.application.mapper;

import com.pranit.tenant.identity.api.PermissionName;
import com.pranit.tenant.identity.api.RoleName;
import com.pranit.tenant.identity.api.UserCredentialView;
import com.pranit.tenant.identity.application.dto.UserResponse;
import com.pranit.tenant.identity.internal.domain.entity.Permission;
import com.pranit.tenant.identity.internal.domain.entity.Role;
import com.pranit.tenant.identity.internal.domain.entity.User;
import org.springframework.stereotype.Component;

import java.util.EnumSet;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Maps {@link User} entities (pre-fetched with roles and role-bound permissions) to immutable DTOs
 * and authentication credential projections.
 */
@Component
public final class UserMapper {

    /**
     * Converts a {@link User} entity to a {@link UserResponse} without triggering lazy loads
     * when queried through N+1-safe {@code @EntityGraph} repository methods.
     */
    public UserResponse toResponse(final User user) {
        return UserResponse.builder()
                .id(user.getId())
                .username(user.getUsername())
                .email(user.getEmail())
                .enabled(user.isEnabled())
                .deleted(user.isDeleted())
                .roles(extractRoleNames(user))
                .effectivePermissions(extractEffectivePermissions(user))
                .version(user.getVersion())
                .createdAt(user.getCreatedAt())
                .updatedAt(user.getUpdatedAt())
                .build();
    }

    /**
     * Converts a {@link User} entity to an authentication {@link UserCredentialView}.
     */
    public UserCredentialView toCredentialView(final User user) {
        return UserCredentialView.builder()
                .id(user.getId())
                .username(user.getUsername())
                .email(user.getEmail())
                .passwordHash(user.getPassword())
                .enabled(user.isEnabled())
                .deleted(user.isDeleted())
                .roles(extractRoleNames(user))
                .permissions(extractEffectivePermissions(user))
                .build();
    }

    public Set<RoleName> extractRoleNames(final User user) {
        return user.getRoles()
                .stream()
                .map(Role::getName)
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(RoleName.class)));
    }

    public Set<PermissionName> extractEffectivePermissions(final User user) {
        return user.getRoles()
                .stream()
                .flatMap(role -> role.getPermissions().stream())
                .map(Permission::getName)
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(PermissionName.class)));
    }
}
