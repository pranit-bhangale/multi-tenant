package com.pranit.tenant.security.api;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.pranit.tenant.identity.api.PermissionName;
import com.pranit.tenant.identity.api.RoleName;
import com.pranit.tenant.identity.api.UserCredentialView;
import com.pranit.tenant.shared.api.CurrentUser;
import lombok.Builder;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Immutable Spring Security {@link UserDetails} and {@link CurrentUser} principal record.
 *
 * <p>Replaces separate JWT principal wrappers with a single strongly-typed security principal
 * shared across authentication, filter validation, and JPA auditing.</p>
 */
@Builder
public record UserDetail(
        UUID userId,
        UUID tenantId,
        String schemaName,
        String username,
        String email,
        @JsonIgnore String password,
        Collection<? extends GrantedAuthority> authorities,
        boolean deleted,
        boolean enabled,
        boolean accountNonExpired,
        boolean accountNonLocked,
        boolean credentialsNonExpired
) implements UserDetails, CurrentUser {

    private static final String ROLE_PREFIX = "ROLE_";
    private static final String PERM_PREFIX = "PERM_";

    /**
     * Compact constructor preserving defensive immutability of granted authorities.
     */
    public UserDetail {
        authorities = authorities == null ? Set.of() : Set.copyOf(authorities);
    }

    /**
     * Builds a {@link UserDetail} from an N+1-hydrated {@link UserCredentialView}.
     */
    public static UserDetail from(
            final UserCredentialView user,
            final UUID tenantId,
            final String schemaName
    ) {
        return UserDetail.builder()
                .userId(user.id())
                .tenantId(tenantId)
                .schemaName(schemaName)
                .username(user.username())
                .email(user.email())
                .password(user.passwordHash())
                .authorities(buildAuthorities(user.roles(), user.permissions()))
                .deleted(user.deleted())
                .enabled(user.enabled())
                .accountNonExpired(true)
                .accountNonLocked(true)
                .credentialsNonExpired(true)
                .build();
    }

    /**
     * Builds a stateless {@link UserDetail} principal from validated {@link ParsedToken} claims.
     */
    public static UserDetail fromToken(final ParsedToken parsed, final String resolvedSchema) {
        return UserDetail.builder()
                .userId(parsed.userId())
                .tenantId(parsed.tenantId())
                .schemaName(resolvedSchema)
                .username(parsed.username())
                .authorities(buildAuthorities(parsed.roles(), parsed.permissions()))
                .deleted(false)
                .enabled(true)
                .accountNonExpired(true)
                .accountNonLocked(true)
                .credentialsNonExpired(true)
                .build();
    }

    private static Set<GrantedAuthority> buildAuthorities(
            final Set<RoleName> roles,
            final Set<PermissionName> permissions
    ) {
        final Set<GrantedAuthority> granted = new HashSet<>();
        if (roles != null) {
            roles.forEach(role -> granted.add(new SimpleGrantedAuthority(ROLE_PREFIX + role.name())));
        }
        if (permissions != null) {
            permissions.forEach(perm -> granted.add(new SimpleGrantedAuthority(PERM_PREFIX + perm.name())));
        }
        return Set.copyOf(granted);
    }

    /**
     * Returns a copy of this {@link UserDetail} with {@code deleted = false}.
     */
    public UserDetail restored() {
        return UserDetail.builder()
                .userId(userId)
                .tenantId(tenantId)
                .schemaName(schemaName)
                .username(username)
                .email(email)
                .password(password)
                .authorities(authorities)
                .deleted(false)
                .enabled(enabled)
                .accountNonExpired(accountNonExpired)
                .accountNonLocked(accountNonLocked)
                .credentialsNonExpired(credentialsNonExpired)
                .build();
    }

    /**
     * @return constant {@link RoleName} values extracted from {@code ROLE_*} authorities
     */
    public Set<RoleName> roles() {
        final Set<RoleName> result = EnumSet.noneOf(RoleName.class);
        for (final GrantedAuthority authority : authorities) {
            final String value = authority.getAuthority();
            if (value != null && value.startsWith(ROLE_PREFIX)) {
                result.add(RoleName.valueOf(value.substring(ROLE_PREFIX.length())));
            }
        }
        return Set.copyOf(result);
    }

    /**
     * @return constant {@link PermissionName} values extracted from {@code PERM_*} authorities
     */
    public Set<PermissionName> permissions() {
        final Set<PermissionName> result = EnumSet.noneOf(PermissionName.class);
        for (final GrantedAuthority authority : authorities) {
            final String value = authority.getAuthority();
            if (value != null && value.startsWith(PERM_PREFIX)) {
                result.add(PermissionName.valueOf(value.substring(PERM_PREFIX.length())));
            }
        }
        return Set.copyOf(result);
    }

    @Override
    public @NullMarked Collection<? extends GrantedAuthority> getAuthorities() {
        return this.authorities;
    }

    @Override
    @JsonIgnore
    public @Nullable String getPassword() {
        return this.password;
    }

    @Override
    public @NullMarked String getUsername() {
        return this.username;
    }

    @Override
    public boolean isAccountNonExpired() {
        return accountNonExpired;
    }

    @Override
    public boolean isAccountNonLocked() {
        return accountNonLocked;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return credentialsNonExpired;
    }

    @Override
    public boolean isEnabled() {
        return enabled && !deleted;
    }
}
