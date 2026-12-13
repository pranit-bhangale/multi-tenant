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
import com.pranit.tenant.shared.api.event.UserSessionInvalidationEvent;
import com.pranit.tenant.shared.api.exception.DuplicateUserException;
import com.pranit.tenant.shared.api.exception.InvalidDomainRequestException;
import com.pranit.tenant.shared.api.exception.RoleNotFoundException;
import com.pranit.tenant.shared.api.exception.UnauthorizedAccessException;
import com.pranit.tenant.shared.api.exception.UserNotFoundException;
import com.pranit.tenant.shared.api.model.CurrentUser;
import com.pranit.tenant.shared.infrastructure.transaction.AfterCommitRunner;
import com.pranit.tenant.tenancy.api.TenantContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Hibernate-backed CRUD service for tenant-scoped {@link User} entities.
 *
 * <p>Avoids N+1 queries using {@code @EntityGraph} hydration on single reads and a two-step
 * ID-page + {@code IN}-graph fetch for paginated listings. Enforces tenant role boundaries,
 * self-modification guards, and post-commit session revocation events.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public final class UserServiceImpl implements UserService {

    private final UserJpaRepository userRepository;
    private final RoleJpaRepository roleRepository;
    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    @Transactional
    public UserResponse createUser(final CreateUserRequest request) {
        TenantContext.requireCurrentTenantSchema();
        final String username = request.username().trim();
        final String email = request.email().trim().toLowerCase(Locale.ROOT);

        validateTenantAssignableRoles(request.roles());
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

        return userMapper.toResponse(userRepository.save(user));
    }

    @Override
    @Transactional
    public void createInitialTenantAdmin(
            final String username,
            final String email,
            final String encodedPassword
    ) {
        final String schema = TenantContext.requireCurrentTenantSchema();
        final String normalizedUsername = username.trim();
        final String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);

        if (userRepository.existsByUsernameIgnoreCase(normalizedUsername)) {
            log.info("Initial tenant admin '{}' already exists in schema {}", normalizedUsername, schema);
            return;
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

        userRepository.save(admin);
        log.info("Migrated initial TENANT_ADMIN user '{}' into schema {}", normalizedUsername, schema);
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponse getUserById(final UUID userId) {
        TenantContext.requireCurrentTenantSchema();
        return userMapper.toResponse(findActiveUser(userId));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<UserResponse> listUsers(
            final int page,
            final int size,
            final boolean includeDeleted,
            final String keyword
    ) {
        TenantContext.requireCurrentTenantSchema();
        final Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.ASC, "username"));
        final Page<UUID> idPage = (keyword == null || keyword.isBlank())
                ? userRepository.findUserIds(includeDeleted, pageable)
                : userRepository.findUserIdsByKeyword(includeDeleted, keyword.trim(), pageable);

        if (idPage.isEmpty()) {
            return buildPageResponse(idPage, List.of());
        }

        final Map<UUID, User> hydratedById = userRepository
                .findDistinctWithRolesAndPermissionsByIdIn(idPage.getContent())
                .stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));

        final List<UserResponse> ordered = idPage.getContent().stream()
                .map(hydratedById::get)
                .filter(Objects::nonNull)
                .map(userMapper::toResponse)
                .toList();

        return buildPageResponse(idPage, ordered);
    }

    @Override
    @Transactional
    public UserResponse assignRoles(final UUID userId, final AssignRolesRequest request) {
        final String schema = TenantContext.requireCurrentTenantSchema();
        final UUID tenantId = TenantContext.getCurrentTenant();
        validateTenantAssignableRoles(request.roles());

        final User user = findActiveUser(userId);
        final Set<Role> resolvedRoles = resolveRoles(request.roles());
        user.setRoles(new HashSet<>(resolvedRoles));
        final UserResponse response = userMapper.toResponse(userRepository.save(user));
        publishSessionInvalidation(tenantId, userId, schema, "roles-updated");
        return response;
    }

    @Override
    @Transactional
    public UserResponse updateStatus(final UUID userId, final boolean enabled) {
        final String schema = TenantContext.requireCurrentTenantSchema();
        final UUID tenantId = TenantContext.getCurrentTenant();
        if (!enabled) {
            guardAgainstSelfDestructiveAction(userId, "disable");
        }
        final User user = findActiveUser(userId);
        user.setEnabled(enabled);
        final UserResponse response = userMapper.toResponse(userRepository.save(user));
        if (!enabled) {
            publishSessionInvalidation(tenantId, userId, schema, "user-disabled");
        }
        return response;
    }

    @Override
    @Transactional
    public void softDeleteUser(final UUID userId) {
        final String schema = TenantContext.requireCurrentTenantSchema();
        final UUID tenantId = TenantContext.getCurrentTenant();
        guardAgainstSelfDestructiveAction(userId, "soft-delete");

        final User user = findActiveUser(userId);
        user.setDeleted(true);
        user.setEnabled(false);
        userRepository.save(user);
        publishSessionInvalidation(tenantId, userId, schema, "user-soft-deleted");
        log.info("Soft-deleted user {} in schema {}", userId, schema);
    }

    @Override
    @Transactional
    public void hardDeleteUser(final UUID userId) {
        final String schema = TenantContext.requireCurrentTenantSchema();
        final UUID tenantId = TenantContext.getCurrentTenant();
        guardAgainstSelfDestructiveAction(userId, "hard-delete");

        final User user = userRepository.findWithRolesAndPermissionsById(userId)
                .orElseThrow(() -> new UserNotFoundException("User not found: " + userId));
        userRepository.delete(user);
        publishSessionInvalidation(tenantId, userId, schema, "user-hard-deleted");
        log.info("Hard-deleted user {} from schema {}", userId, schema);
    }

    private void publishSessionInvalidation(
            final UUID tenantId, final UUID userId, final String schema, final String reason
    ) {
        AfterCommitRunner.runAfterCommit(() -> eventPublisher.publishEvent(
                UserSessionInvalidationEvent.builder()
                        .tenantId(tenantId)
                        .userId(userId)
                        .schemaName(schema)
                        .reason(reason)
                        .build()
        ));
    }

    private void validateTenantAssignableRoles(final Set<RoleName> requestedRoles) {
        final boolean containsPlatformRole = requestedRoles.stream().anyMatch(RoleName::isPlatformOnly);
        if (containsPlatformRole) {
            throw new InvalidDomainRequestException("Platform-only roles cannot be assigned inside a tenant schema.");
        }
        if (requestedRoles.contains(RoleName.TENANT_ADMIN)) {
            final Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.isAuthenticated()) {
                final boolean isTenantAdmin = auth.getAuthorities().stream()
                        .anyMatch(a -> "ROLE_TENANT_ADMIN".equals(a.getAuthority()));
                if (!isTenantAdmin) {
                    throw new UnauthorizedAccessException(
                            "Only a TENANT_ADMIN may assign the TENANT_ADMIN role.");
                }
            }
        }
    }

    private void guardAgainstSelfDestructiveAction(final UUID targetUserId, final String action) {
        final Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof CurrentUser currentUser
                && targetUserId.equals(currentUser.userId())) {
            throw new InvalidDomainRequestException("Authenticated user cannot " + action + " their own account.");
        }
    }

    private PageResponse<UserResponse> buildPageResponse(final Page<UUID> idPage, final List<UserResponse> contents) {
        return PageResponse.<UserResponse>builder()
                .contents(contents)
                .page(idPage.getNumber())
                .size(idPage.getSize())
                .totalElements(idPage.getTotalElements())
                .totalPages(idPage.getTotalPages())
                .first(idPage.isFirst())
                .last(idPage.isLast())
                .build();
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
