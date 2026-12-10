package com.pranit.tenant.identity.application.mapper;

import com.pranit.tenant.identity.api.PermissionName;
import com.pranit.tenant.identity.application.dto.PermissionResponse;
import com.pranit.tenant.identity.application.dto.RoleResponse;
import com.pranit.tenant.identity.internal.domain.entity.Permission;
import com.pranit.tenant.identity.internal.domain.entity.Role;
import org.springframework.stereotype.Component;

import java.util.EnumSet;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Maps {@link Role} and {@link Permission} entities into immutable record DTOs.
 */
@Component
public final class RoleMapper {

    /**
     * Maps a {@link Role} entity and its eagerly loaded {@link Permission} set to {@link RoleResponse}.
     */
    public RoleResponse toResponse(final Role role) {
        final Set<PermissionName> permissions = role.getPermissions()
                .stream()
                .map(Permission::getName)
                .collect(Collectors.toCollection(() ->
                        EnumSet.noneOf(PermissionName.class)));
        return RoleResponse.builder()
                .id(role.getId())
                .name(role.getName())
                .description(role.getDescription())
                .permissions(permissions)
                .build();
    }

    /**
     * Maps a {@link Permission} entity to {@link PermissionResponse}.
     */
    public PermissionResponse toPermissionResponse(final Permission permission) {
        return PermissionResponse.builder()
                .id(permission.getId())
                .name(permission.getName())
                .description(permission.getDescription())
                .build();
    }
}
