package com.pranit.tenant.identity.application.service.impl;

import com.pranit.tenant.identity.api.PermissionName;
import com.pranit.tenant.identity.api.RoleName;
import com.pranit.tenant.identity.application.dto.AssignPermissionsRequest;
import com.pranit.tenant.identity.application.dto.PermissionResponse;
import com.pranit.tenant.identity.application.dto.RoleResponse;
import com.pranit.tenant.identity.application.mapper.RoleMapper;
import com.pranit.tenant.identity.application.service.RoleService;
import com.pranit.tenant.identity.internal.domain.entity.Permission;
import com.pranit.tenant.identity.internal.domain.entity.Role;
import com.pranit.tenant.identity.internal.repository.jpa.PermissionJpaRepository;
import com.pranit.tenant.identity.internal.repository.jpa.RoleJpaRepository;
import com.pranit.tenant.shared.api.exception.InvalidDomainRequestException;
import com.pranit.tenant.shared.api.exception.PermissionNotFoundException;
import com.pranit.tenant.shared.api.exception.RoleNotFoundException;
import com.pranit.tenant.tenancy.api.TenantContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Hibernate-backed implementation of {@link RoleService} managing tenant-local roles
 * and role-bound permissions inside the active tenant schema.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RoleServiceImpl implements RoleService {

    private final RoleJpaRepository roleRepository;
    private final PermissionJpaRepository permissionRepository;
    private final RoleMapper roleMapper;

    @Override
    @Transactional(readOnly = true)
    public List<RoleResponse> listRoles() {
        TenantContext.requireCurrentTenantSchema();
        return roleRepository.findAllWithPermissionsByOrderByNameAsc()
                .stream()
                .map(roleMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<PermissionResponse> listPermissions() {
        TenantContext.requireCurrentTenantSchema();
        return permissionRepository.findAllByOrderByNameAsc()
                .stream()
                .map(roleMapper::toPermissionResponse)
                .toList();
    }

    @Override
    @Transactional
    public RoleResponse assignPermissionsToRole(
            final RoleName roleName, final AssignPermissionsRequest request
    ) {
        TenantContext.requireCurrentTenantSchema();
        if (roleName.isPlatformOnly()) {
            throw new InvalidDomainRequestException("Cannot modify platform-only role inside a tenant schema: " + roleName);
        }
        final Set<PermissionName> requestedNames = request.permissions();
        if (requestedNames.stream().anyMatch(PermissionName::isPlatformOnly)) {
            throw new InvalidDomainRequestException("Platform-only permissions cannot be assigned to tenant roles.");
        }
        if (roleName == RoleName.TENANT_ADMIN && !requestedNames.contains(PermissionName.ROLE_MANAGE)) {
            throw new InvalidDomainRequestException("TENANT_ADMIN must retain ROLE_MANAGE permission to prevent lockout.");
        }

        final Role role = roleRepository.findWithPermissionsByName(roleName)
                .orElseThrow(() -> new RoleNotFoundException("Role not found in tenant schema: " + roleName));

        final Set<Permission> resolvedPermissions = requestedNames.isEmpty()
                ? Set.of() : permissionRepository.findByNameIn(requestedNames);
        if (resolvedPermissions.size() != requestedNames.size()) {
            final Set<PermissionName> found = resolvedPermissions.stream()
                    .map(Permission::getName)
                    .collect(Collectors.toSet());
            final Set<PermissionName> missing = requestedNames.stream()
                    .filter(p -> !found.contains(p))
                    .collect(Collectors.toSet());
            throw new PermissionNotFoundException("Unknown permissions in tenant schema: " + missing);
        }

        role.setPermissions(new HashSet<>(resolvedPermissions));
        final Role saved = roleRepository.save(role);
        log.info("Updated permissions for role {} in schema {}", roleName, TenantContext.getCurrentSchema());
        return roleMapper.toResponse(saved);
    }

    @Override
    @Transactional
    public void ensureDefaultRolesAndPermissions() {
        final String schema = TenantContext.requireCurrentTenantSchema();
        final Map<PermissionName, Permission> permissionByName = new EnumMap<>(PermissionName.class);
        permissionRepository.findAll().forEach(p -> permissionByName.put(p.getName(), p));
        for (final PermissionName permissionName : PermissionName.values()) {
            if (permissionName.isPlatformOnly()) continue;
            permissionByName.computeIfAbsent(permissionName, name ->
                    permissionRepository.save(Permission.builder()
                            .name(name)
                            .description(name.getDescription())
                            .build()));
        }
        final Map<RoleName, Role> roleByName = new EnumMap<>(RoleName.class);
        roleRepository.findAllWithPermissionsByOrderByNameAsc().forEach(r -> roleByName.put(r.getName(), r));
        for (final RoleName roleName : RoleName.values()) {
            if (roleName.isPlatformOnly()) continue;
            roleByName.computeIfAbsent(roleName, name -> {
                final Set<Permission> defaults = name.getDefaultPermissions()
                        .stream()
                        .map(permissionByName::get)
                        .collect(Collectors.toCollection(HashSet::new));
                return roleRepository.save(Role.builder()
                        .name(name)
                        .description(name.getDescription())
                        .permissions(defaults)
                        .build());
            });
        }
        log.debug("Verified constant roles and permissions inside tenant schema {}", schema);
    }
}
