package com.pranit.tenant;

import com.pranit.tenant.identity.application.handler.TenantApprovedEventListener;
import com.pranit.tenant.identity.application.service.RoleService;
import com.pranit.tenant.identity.application.service.UserService;
import com.pranit.tenant.shared.api.event.TenantApprovedEvent;
import com.pranit.tenant.tenancy.api.TenantContext;
import org.junit.jupiter.api.Test;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/**
 * Verifies {@link TenantApprovedEventListener} switches {@link TenantContext} to the newly
 * provisioned schema, verifies constant roles/permissions, creates the initial tenant admin,
 * and cleans up {@link TenantContext} afterwards.
 */
class TenantApprovedEventListenerTest {

    @Test
    void migratesInitialAdminIntoProvisionedTenantSchemaAndClearsContext() {
        final RoleService roleService = mock(RoleService.class);
        final UserService userService = mock(UserService.class);
        final TenantApprovedEventListener listener = new TenantApprovedEventListener(roleService, userService);

        final UUID tenantId = UUID.randomUUID();
        final AtomicReference<String> capturedSchema = new AtomicReference<>();

        doAnswer(invocation -> {
            capturedSchema.set(TenantContext.getCurrentSchema());
            return null;
        }).when(roleService).ensureDefaultRolesAndPermissions();

        final TenantApprovedEvent event = TenantApprovedEvent.builder()
                .tenantId(tenantId)
                .companyCode("acme")
                .schemaName("tenant_acme")
                .adminUsername("acme_admin")
                .adminEmail("admin@acme.com")
                .adminPassword("$2a$10$encoded")
                .build();

        listener.onTenantApproved(event);

        assertThat(capturedSchema.get()).isEqualTo("tenant_acme");
        verify(roleService).ensureDefaultRolesAndPermissions();
        verify(userService).createInitialTenantAdmin("acme_admin", "admin@acme.com", "$2a$10$encoded");
        assertThat(TenantContext.getCurrentTenant()).isNull();
        assertThat(TenantContext.getCurrentSchema()).isNull();
    }
}
