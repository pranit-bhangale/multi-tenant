package com.pranit.tenant;

import com.pranit.tenant.identity.api.PermissionName;
import com.pranit.tenant.identity.api.RoleName;
import com.pranit.tenant.identity.api.UserCredentialView;
import com.pranit.tenant.security.api.UserDetail;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies {@link UserDetail} behavior for {@code UserDetails}, {@code CurrentUser},
 * {@code restored()}, and authority extraction.
 */
class UserDetailTest {

    @Test
    void buildsFromCredentialViewAndSupportsRestoredCopy() {
        final UUID userId = UUID.randomUUID();
        final UUID tenantId = UUID.randomUUID();
        final UserCredentialView view = UserCredentialView.builder()
                .id(userId)
                .username("admin")
                .email("admin@acme.com")
                .passwordHash("hashed")
                .enabled(true)
                .deleted(true)
                .roles(Set.of(RoleName.TENANT_ADMIN))
                .permissions(Set.of(PermissionName.USER_READ, PermissionName.ROLE_MANAGE))
                .build();

        final UserDetail deletedDetail = UserDetail.from(view, tenantId, "tenant_acme");
        assertThat(deletedDetail.userId()).isEqualTo(userId);
        assertThat(deletedDetail.tenantId()).isEqualTo(tenantId);
        assertThat(deletedDetail.isEnabled()).isFalse();
        assertThat(deletedDetail.roles()).containsExactly(RoleName.TENANT_ADMIN);
        assertThat(deletedDetail.permissions())
                .containsExactlyInAnyOrder(PermissionName.USER_READ, PermissionName.ROLE_MANAGE);

        final UserDetail restored = deletedDetail.restored();
        assertThat(restored.deleted()).isFalse();
        assertThat(restored.isEnabled()).isTrue();
    }
}
