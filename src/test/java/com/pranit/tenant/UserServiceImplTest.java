package com.pranit.tenant;

import com.pranit.tenant.identity.api.PermissionName;
import com.pranit.tenant.identity.api.RoleName;
import com.pranit.tenant.identity.application.dto.AssignRolesRequest;
import com.pranit.tenant.identity.application.dto.CreateUserRequest;
import com.pranit.tenant.identity.application.dto.UserResponse;
import com.pranit.tenant.identity.application.mapper.UserMapper;
import com.pranit.tenant.identity.application.service.impl.UserServiceImpl;
import com.pranit.tenant.identity.internal.domain.entity.Permission;
import com.pranit.tenant.identity.internal.domain.entity.Role;
import com.pranit.tenant.identity.internal.domain.entity.User;
import com.pranit.tenant.identity.internal.repository.jpa.RoleJpaRepository;
import com.pranit.tenant.identity.internal.repository.jpa.UserJpaRepository;
import com.pranit.tenant.security.api.UserDetail;
import com.pranit.tenant.shared.api.event.UserSessionInvalidationEvent;
import com.pranit.tenant.shared.api.exception.InvalidDomainRequestException;
import com.pranit.tenant.shared.api.exception.TenantContextMissingException;
import com.pranit.tenant.shared.api.exception.UnauthorizedAccessException;
import com.pranit.tenant.tenancy.api.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link UserServiceImpl} covering tenant context enforcement, role-derived
 * permissions, platform-role & privilege-escalation guards, self-modification protection,
 * session invalidation events, soft delete, and hard delete.
 */
class UserServiceImplTest {

    private final UserJpaRepository userRepository = mock(UserJpaRepository.class);
    private final RoleJpaRepository roleRepository = mock(RoleJpaRepository.class);
    private final ApplicationEventPublisher eventPublisher = mock(ApplicationEventPublisher.class);
    private final UserServiceImpl userService = new UserServiceImpl(
            userRepository, roleRepository, new UserMapper(), new BCryptPasswordEncoder(), eventPublisher
    );

    @AfterEach
    void tearDown() {
        TenantContext.clear();
        SecurityContextHolder.clearContext();
    }

    @Test
    void rejectsUserOperationsWithoutActiveTenantSchema() {
        TenantContext.setCurrentSchema(TenantContext.PLATFORM_SCHEMA);
        final CreateUserRequest request = CreateUserRequest.builder()
                .username("alice")
                .email("alice@acme.com")
                .password("SecretPass123")
                .roles(Set.of(RoleName.USER))
                .build();

        assertThatThrownBy(() -> userService.createUser(request))
                .isInstanceOf(TenantContextMissingException.class);
    }

    @Test
    void rejectsPlatformOnlyRolesAndNonAdminTenantAdminAssignment() {
        final UUID tenantId = UUID.randomUUID();
        TenantContext.setCurrentTenant(tenantId);
        TenantContext.setCurrentSchema("tenant_acme");

        assertThatThrownBy(() -> userService.createUser(CreateUserRequest.builder()
                .username("alice")
                .email("alice@acme.com")
                .password("SecretPass123")
                .roles(Set.of(RoleName.PLATFORM_ADMIN))
                .build()))
                .isInstanceOf(InvalidDomainRequestException.class);

        final UserDetail manager = UserDetail.builder()
                .userId(UUID.randomUUID())
                .tenantId(tenantId)
                .schemaName("tenant_acme")
                .username("manager")
                .authorities(Set.of(new SimpleGrantedAuthority("ROLE_MANAGER")))
                .build();
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(manager, null, manager.getAuthorities()));

        assertThatThrownBy(() -> userService.assignRoles(UUID.randomUUID(), AssignRolesRequest.builder()
                .roles(Set.of(RoleName.TENANT_ADMIN))
                .build()))
                .isInstanceOf(UnauthorizedAccessException.class);
    }

    @Test
    void createsUserWithRoleBoundPermissions() {
        TenantContext.setCurrentTenant(UUID.randomUUID());
        TenantContext.setCurrentSchema("tenant_acme");

        final Permission readPerm = Permission.builder()
                .id(UUID.randomUUID())
                .name(PermissionName.USER_READ)
                .description("Read users")
                .build();
        final Role analystRole = Role.builder()
                .id(UUID.randomUUID())
                .name(RoleName.ANALYST)
                .description("Analyst")
                .permissions(Set.of(readPerm))
                .build();

        when(userRepository.existsByUsernameIgnoreCase("alice")).thenReturn(false);
        when(userRepository.existsByEmailIgnoreCase("alice@acme.com")).thenReturn(false);
        when(roleRepository.findWithPermissionsByNameIn(Set.of(RoleName.ANALYST)))
                .thenReturn(Set.of(analystRole));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            final User u = inv.getArgument(0);
            u.setId(UUID.randomUUID());
            return u;
        });

        final UserResponse response = userService.createUser(CreateUserRequest.builder()
                .username("alice")
                .email("alice@acme.com")
                .password("SecretPass123")
                .roles(Set.of(RoleName.ANALYST))
                .build());

        assertThat(response.roles()).containsExactly(RoleName.ANALYST);
        assertThat(response.effectivePermissions()).containsExactly(PermissionName.USER_READ);
        assertThat(response.enabled()).isTrue();
        assertThat(response.deleted()).isFalse();
    }

    @Test
    void softDeleteMarksDeletedDisablesAndPublishesSessionInvalidation() {
        final UUID tenantId = UUID.randomUUID();
        TenantContext.setCurrentTenant(tenantId);
        TenantContext.setCurrentSchema("tenant_acme");
        final UUID userId = UUID.randomUUID();
        final User user = User.builder()
                .id(userId)
                .username("alice")
                .email("alice@acme.com")
                .password("encoded")
                .enabled(true)
                .deleted(false)
                .build();

        when(userRepository.findWithRolesAndPermissionsByIdAndDeletedFalse(userId))
                .thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        userService.softDeleteUser(userId);

        assertThat(user.isDeleted()).isTrue();
        assertThat(user.isEnabled()).isFalse();
        verify(userRepository).save(user);
        verify(userRepository, never()).delete(any());
        verify(eventPublisher).publishEvent(any(UserSessionInvalidationEvent.class));
    }

    @Test
    void preventsSelfSoftDeleteAndHardDeletesPhysically() {
        final UUID tenantId = UUID.randomUUID();
        final UUID callerId = UUID.randomUUID();
        TenantContext.setCurrentTenant(tenantId);
        TenantContext.setCurrentSchema("tenant_acme");

        final UserDetail caller = UserDetail.builder()
                .userId(callerId)
                .tenantId(tenantId)
                .schemaName("tenant_acme")
                .username("admin")
                .authorities(Set.of(new SimpleGrantedAuthority("ROLE_TENANT_ADMIN")))
                .build();
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(caller, null, caller.getAuthorities()));

        assertThatThrownBy(() -> userService.softDeleteUser(callerId))
                .isInstanceOf(InvalidDomainRequestException.class);

        final UUID otherUserId = UUID.randomUUID();
        final User other = User.builder()
                .id(otherUserId)
                .username("alice")
                .email("alice@acme.com")
                .password("encoded")
                .build();

        when(userRepository.findWithRolesAndPermissionsById(otherUserId)).thenReturn(Optional.of(other));

        userService.hardDeleteUser(otherUserId);

        verify(userRepository).delete(other);
        verify(eventPublisher).publishEvent(any(UserSessionInvalidationEvent.class));
    }
}
