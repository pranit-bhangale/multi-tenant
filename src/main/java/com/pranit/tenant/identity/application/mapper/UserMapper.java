package com.pranit.tenant.identity.application.mapper;

import com.pranit.tenant.identity.api.PermissionName;
import com.pranit.tenant.identity.api.RoleName;
import com.pranit.tenant.identity.application.dto.UserResponse;
import com.pranit.tenant.identity.internal.domain.entity.Permission;
import com.pranit.tenant.identity.internal.domain.entity.Role;
import com.pranit.tenant.identity.internal.domain.entity.User;
import org.springframework.stereotype.Component;

import java.util.EnumSet;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Maps {@link User} entities (pre-fetched with roles and role-bound permissions) to immutable DTOs.
 */
@Component
public final class UserMapper {

    /**
     * Converts a {@link User} entity to a {@link UserResponse} without triggering lazy loads
     * when queried through N+1-safe {@code @EntityGraph} repository methods.
     *
     * @param user hydrated user entity
     * @return immutable {@link UserResponse}
     */
    public UserResponse toResponse(final User user) {
        final Set<RoleName> roleNames = user.getRoles()
                .stream()
                .map(Role::getName)
                .collect(Collectors.toCollection(() ->
                        EnumSet.noneOf(RoleName.class)));

        final Set<PermissionName> effectivePermissions = user.getRoles()
                .stream()
                .flatMap(role -> role.getPermissions().stream())
                .map(Permission::getName)
                .collect(Collectors.toCollection(() ->
                        EnumSet.noneOf(PermissionName.class)));

        return UserResponse.builder()
                .id(user.getId())
                .username(user.getUsername())
                .email(user.getEmail())
                .enabled(user.isEnabled())
                .deleted(user.isDeleted())
                .roles(roleNames)
                .effectivePermissions(effectivePermissions)
                .version(user.getVersion())
                .createdAt(user.getCreatedAt())
                .updatedAt(user.getUpdatedAt())
                .build();
    }
}
