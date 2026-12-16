package com.pranit.tenant.identity.application.service.impl;

import com.pranit.tenant.identity.api.RoleName;
import com.pranit.tenant.identity.api.UserAuthGateway;
import com.pranit.tenant.identity.api.UserCredentialView;
import com.pranit.tenant.identity.api.UserSummary;
import com.pranit.tenant.identity.application.dto.CreateUserRequest;
import com.pranit.tenant.identity.application.dto.UserResponse;
import com.pranit.tenant.identity.application.mapper.UserMapper;
import com.pranit.tenant.identity.application.service.UserService;
import com.pranit.tenant.identity.internal.domain.entity.Role;
import com.pranit.tenant.identity.internal.domain.entity.User;
import com.pranit.tenant.identity.internal.repository.jpa.RoleJpaRepository;
import com.pranit.tenant.identity.internal.repository.jpa.UserJpaRepository;
import com.pranit.tenant.shared.api.exception.RoleNotFoundException;
import com.pranit.tenant.tenancy.api.TenantContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/**
 * {@link UserAuthGateway} implementation bridging {@code security}/{@code auth} and {@code identity}
 * while preserving N+1-free entity hydration inside either {@code platform} or tenant schemas.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserAuthGatewayImpl implements UserAuthGateway {

    private final UserJpaRepository userRepository;
    private final RoleJpaRepository roleRepository;
    private final UserService userService;
    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional(readOnly = true)
    public Optional<UserCredentialView> findForAuthenticationByUsername(final String username) {
        ensureSchemaBound();
        return userRepository.findWithRolesAndPermissionsByUsernameIgnoreCaseAndDeletedFalse(username.trim())
                .map(userMapper::toCredentialView);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<UserCredentialView> findForAuthenticationById(final UUID userId) {
        ensureSchemaBound();
        return userRepository.findWithRolesAndPermissionsByIdAndDeletedFalse(userId)
                .map(userMapper::toCredentialView);
    }

    @Override
    @Transactional
    public UserSummary registerStandardUser(final String username, final String email, final String rawPassword) {
        final UserResponse created = userService.createUser(CreateUserRequest.builder()
                .username(username)
                .email(email)
                .password(rawPassword)
                .roles(Set.of(RoleName.USER))
                .build());
        return UserSummary.builder()
                .id(created.id())
                .username(created.username())
                .email(created.email())
                .enabled(created.enabled())
                .deleted(created.deleted())
                .roles(created.roles())
                .build();
    }

    @Override
    @Transactional
    public void ensurePlatformAdminExists(final String username, final String email, final String rawPassword) {
        final String normalizedUsername = username.trim();
        if (userRepository.existsByUsernameIgnoreCase(normalizedUsername)) {
            log.debug("Default PLATFORM_ADMIN '{}' already exists in platform schema", normalizedUsername);
            return;
        }
        final Role platformAdminRole = roleRepository.findWithPermissionsByName(RoleName.PLATFORM_ADMIN)
                .orElseThrow(() -> new RoleNotFoundException("PLATFORM_ADMIN role missing from platform schema."));
        final Set<Role> roles = new HashSet<>();
        roles.add(platformAdminRole);
        final User admin = User.builder()
                .username(normalizedUsername)
                .email(email.trim().toLowerCase(Locale.ROOT))
                .password(passwordEncoder.encode(rawPassword))
                .enabled(true)
                .deleted(false)
                .roles(roles)
                .build();
        userRepository.save(admin);
        log.info("Seeded default PLATFORM_ADMIN '{}' in platform.users", normalizedUsername);
    }

    private void ensureSchemaBound() {
        final String schema = TenantContext.getCurrentSchema();
        if (schema == null || schema.isBlank()) TenantContext.setCurrentSchema(TenantContext.PLATFORM_SCHEMA);
    }
}
