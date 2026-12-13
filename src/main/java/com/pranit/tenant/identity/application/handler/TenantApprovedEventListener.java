package com.pranit.tenant.identity.application.handler;

import com.pranit.tenant.identity.application.service.RoleService;
import com.pranit.tenant.identity.application.service.UserService;
import com.pranit.tenant.shared.api.event.TenantApprovedEvent;
import com.pranit.tenant.tenancy.api.TenantContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Handles {@link TenantApprovedEvent} by switching {@link TenantContext} to the newly
 * provisioned PostgreSQL schema, verifying seeded constant roles/permissions, and migrating
 * the initial {@code TENANT_ADMIN} user into the tenant's {@code users} table.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public final class TenantApprovedEventListener {

    private final RoleService roleService;
    private final UserService userService;

    /**
     * Migrates constant roles/permissions verification and initial admin creation into
     * the newly created tenant schema.
     *
     * @param event approved tenant metadata published after schema migrations succeed
     */
    @EventListener
    public void onTenantApproved(final TenantApprovedEvent event) {
        log.info("Migrating initial admin '{}' into schema '{}' for tenant {}",
                event.adminUsername(), event.schemaName(), event.tenantId());
        TenantContext.runWithTenant(event.tenantId(), event.schemaName(), () -> {
            roleService.ensureDefaultRolesAndPermissions();
            userService.createInitialTenantAdmin(event.adminUsername(), event.adminEmail(), event.adminPassword());
        });
    }
}
