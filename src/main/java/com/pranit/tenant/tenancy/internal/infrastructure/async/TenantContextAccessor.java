package com.pranit.tenant.tenancy.internal.infrastructure.async;

import com.pranit.tenant.tenancy.api.TenantContext;
import io.micrometer.context.ThreadLocalAccessor;
import lombok.Builder;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Micrometer {@link ThreadLocalAccessor} bridging {@link TenantContext} across async and
 * context-propagated execution boundaries.
 */
@Component
public final class TenantContextAccessor
        implements ThreadLocalAccessor<TenantContextAccessor.Snapshot> {

    public static final String KEY = "multi-tenant.context";

    @Override
    public @NonNull Object key() {
        return KEY;
    }

    @Override
    public @Nullable Snapshot getValue() {
        final UUID tenantId = TenantContext.getCurrentTenant();
        final String schema = TenantContext.getCurrentSchema();
        if (tenantId == null && schema == null) {
            return null;
        }
        return Snapshot.builder()
                .tenantId(tenantId)
                .schemaName(schema)
                .build();
    }

    @Override
    public void setValue(final @NonNull Snapshot value) {
        TenantContext.setCurrentTenant(value.tenantId());
        TenantContext.setCurrentSchema(value.schemaName());
    }

    @Override
    public void setValue() {
        TenantContext.clear();
    }

    /**
     * Immutable snapshot of {@link TenantContext} values captured for propagation.
     */
    @Builder
    public record Snapshot(UUID tenantId, String schemaName) {
    }
}
