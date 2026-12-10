package com.pranit.tenant.identity.application.service.impl;

import com.pranit.tenant.identity.api.RoleName;
import com.pranit.tenant.identity.application.dto.AssignRolesRequest;
import com.pranit.tenant.identity.application.dto.CreateUserRequest;
import com.pranit.tenant.identity.application.dto.UserResponse;
import com.pranit.tenant.identity.application.mapper.UserMapper;
import com.pranit.tenant.identity.application.service.UserService;
import com.pranit.tenant.identity.internal.domain.entity.Role;
import com.pranit.tenant.identity.internal.domain.entity.User;
import com.pranit.tenant.identity.internal.repository.jpa.RoleJpaRepository;
import com.pranit.tenant.identity.internal.repository.jpa.UserJpaRepository;
import com.pranit.tenant.shared.api.dto.PageResponse;
import com.pranit.tenant.shared.api.exception.DuplicateUserException;
import com.pranit.tenant.shared.api.exception.RoleNotFoundException;
import com.pranit.tenant.shared.api.exception.UserNotFoundException;
import com.pranit.tenant.tenancy.api.TenantContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Hibernate-backed CRUD service for tenant-scoped {@link User} entities.
 *
 * <p>Avoids N+1 queries using {@code @EntityGraph} hydration on single reads and a two-step
 * ID-page + {@code IN}-graph fetch for paginated listings.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public final class UserServiceImpl implements UserService {

    private final UserJpaRepository userRepository;
    private final RoleJpaRepository roleRepository;
    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public UserResponse createUser(final CreateUserRequest request) {
        TenantContext.requireCurrentTenantSchema();
        final String username = request.username().trim();
        final String email = request.email().trim().toLowerCase(Locale.ROOT);

        validateUniqueness(username, email);
        final Set<Role> roles = resolveRoles(request.roles());

        final User user = User.builder()
                .username(username)
                .email(email)
                .password(passwordEncoder.encode(request.password()))
                .enabled(true)
                .deleted(false)
                .roles(new HashSet<>(roles))
                .build();

        final User saved = userRepository.save(user);
        return userMapper.toResponse(saved);
    }

    @Override
    @Transactional
    public UserResponse createInitialTenantAdmin(
            final String username,
            final String email,
            final String encodedPassword
    ) {
        final String schema = TenantContext.requireCurrentTenantSchema();
        final String normalizedUsername = username.trim();
        final String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);

        if (userRepository.existsByUsernameIgnoreCase(normalizedUsername)) {
            log.info("Initial tenant admin '{}' already exists in schema {}", normalizedUsername, schema);
            return userRepository.findAll().stream()
                    .filter(u -> u.getUsername().equalsIgnoreCase(normalizedUsername))
                    .findFirst()
                    .flatMap(u -> userRepository.findWithRolesAndPermissionsById(u.getId()))
                    .map(userMapper::toResponse)
                    .orElseThrow();
        }

        final Set<Role> adminRoles = resolveRoles(Set.of(RoleName.TENANT_ADMIN));
        final User admin = User.builder()
                .username(normalizedUsername)
                .email(normalizedEmail)
                .password(encodedPassword)
                .enabled(true)
                .deleted(false)
                .roles(new HashSet<>(adminRoles))
                .build();

        final User saved = userRepository.save(admin);
        log.info("Migrated initial TENANT_ADMIN user '{}' into schema {}", normalizedUsername, schema);
        return userMapper.toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponse getUserById(final UUID userId) {
        TenantContext.requireCurrentTenantSchema();
        final User user = findActiveUser(userId);
        return userMapper.toResponse(user);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<UserResponse> listUsers(
            final int page,
            final int size,
            final boolean includeDeleted
    ) {
        TenantContext.requireCurrentTenantSchema();
        final Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.ASC, "username"));
        final Page<UUID> idPage = userRepository.findUserIds(includeDeleted, pageable);

        if (idPage.isEmpty()) {
            return PageResponse.<UserResponse>builder()
                    .contents(List.of())
                    .page(idPage.getNumber())
                    .size(idPage.getSize())
                    .totalElements(0)
                    .totalPages(0)
                    .first(idPage.isFirst())
                    .last(idPage.isLast())
                    .build();
        }

        final Map<UUID, User> hydratedById = userRepository
                .findDistinctWithRolesAndPermissionsByIdIn(idPage.getContent())
                .stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));

        final List<UserResponse> ordered = idPage.getContent().stream()
                .map(hydratedById::get)
                .map(userMapper::toResponse)
                .toList();

        return PageResponse.<UserResponse>builder()
                .contents(ordered)
                .page(idPage.getNumber())
                .size(idPage.getSize())
                .totalElements(idPage.getTotalElements())
                .totalPages(idPage.getTotalPages())
                .first(idPage.isFirst())
                .last(idPage.isLast())
                .build();
    }

    @Override
    @Transactional
    public UserResponse assignRoles(final UUID userId, final AssignRolesRequest request) {
        TenantContext.requireCurrentTenantSchema();
        final User user = findActiveUser(userId);
        final Set<Role> resolvedRoles = resolveRoles(request.roles());
        user.setRoles(new HashSet<>(resolvedRoles));
        return userMapper.toResponse(userRepository.save(user));
    }

    @Override
    @Transactional
    public UserResponse updateStatus(final UUID userId, final boolean enabled) {
        TenantContext.requireCurrentTenantSchema();
        final User user = findActiveUser(userId);
        user.setEnabled(enabled);
        return userMapper.toResponse(userRepository.save(user));
    }

    @Override
    @Transactional
    public void softDeleteUser(final UUID userId) {
        TenantContext.requireCurrentTenantSchema();
        final User user = findActiveUser(userId);
        user.setDeleted(true);
        user.setEnabled(false);
        userRepository.save(user);
        log.info("Soft-deleted user {} in schema {}", userId, TenantContext.getCurrentSchema());
    }

    @Override
    @Transactional
    public void hardDeleteUser(final UUID userId) {
        TenantContext.requireCurrentTenantSchema();
        final User user = userRepository.findWithRolesAndPermissionsById(userId)
                .orElseThrow(() -> new UserNotFoundException("User not found: " + userId));
        userRepository.delete(user);
        log.info("Hard-deleted user {} from schema {}", userId, TenantContext.getCurrentSchema());
    }

    private User findActiveUser(final UUID userId) {
        return userRepository.findWithRolesAndPermissionsByIdAndDeletedFalse(userId)
                .orElseThrow(() -> new UserNotFoundException("Active user not found: " + userId));
    }

    private void validateUniqueness(final String username, final String email) {
        if (userRepository.existsByUsernameIgnoreCase(username)) {
            throw new DuplicateUserException(
                    "Username '" + username + "' already exists in tenant.",
                    Map.of("username", username));
        }
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new DuplicateUserException(
                    "Email '" + email + "' already exists in tenant.",
                    Map.of("email", email));
        }
    }

    private Set<Role> resolveRoles(final Set<RoleName> roleNames) {
        final Set<Role> resolved = roleRepository.findWithPermissionsByNameIn(roleNames);
        if (resolved.size() != roleNames.size()) {
            final Set<RoleName> found = resolved.stream().map(Role::getName).collect(Collectors.toSet());
            final Set<RoleName> missing = roleNames.stream()
                    .filter(r -> !found.contains(r))
                    .collect(Collectors.toSet());
            throw new RoleNotFoundException("Roles not found in active tenant schema: " + missing);
        }
        return resolved;
    }
}
