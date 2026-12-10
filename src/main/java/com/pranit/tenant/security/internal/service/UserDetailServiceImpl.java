package com.pranit.tenant.security.internal.service;

import com.pranit.tenant.identity.api.UserAuthGateway;
import com.pranit.tenant.identity.api.UserCredentialView;
import com.pranit.tenant.security.api.UserDetail;
import com.pranit.tenant.security.api.UserDetailService;
import com.pranit.tenant.shared.api.exception.UserNotFoundException;
import com.pranit.tenant.tenancy.api.TenantContext;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NullMarked;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * {@link UserDetailService} implementation loading {@link UserDetail} principals
 * for both platform-schema administrators and tenant-schema users via {@link UserAuthGateway}.
 */
@Service
@NullMarked
@RequiredArgsConstructor
public final class UserDetailServiceImpl implements UserDetailService {

    private final UserAuthGateway userAuthGateway;

    @Override
    public UserDetails loadUserByUsername(final String username) throws UsernameNotFoundException {
        final UUID tenantId = TenantContext.getCurrentTenant();
        final String schema = resolveEffectiveSchema();
        final UserCredentialView user = userAuthGateway.findForAuthenticationByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + username));
        return UserDetail.from(user, tenantId, schema);
    }

    @Override
    public UserDetail loadUserById(final UUID userId) {
        final UUID tenantId = TenantContext.getCurrentTenant();
        final String schema = resolveEffectiveSchema();
        final UserCredentialView user = userAuthGateway.findForAuthenticationById(userId)
                .orElseThrow(() -> new UserNotFoundException("User not found: " + userId));
        return UserDetail.from(user, tenantId, schema);
    }

    private String resolveEffectiveSchema() {
        final String schema = TenantContext.getCurrentSchema();
        return (schema == null || schema.isBlank()) ? TenantContext.PLATFORM_SCHEMA : schema;
    }
}
