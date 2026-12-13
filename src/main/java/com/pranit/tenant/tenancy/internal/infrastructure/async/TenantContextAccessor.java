package com.pranit.tenant.tenancy.internal.infrastructure.async;

import com.pranit.tenant.tenancy.api.TenantContext;
import com.pranit.tenant.tenancy.api.TenantContext.Snapshot;
import io.micrometer.context.ThreadLocalAccessor;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/**
 * Micrometer {@link ThreadLocalAccessor} bridging {@link TenantContext} across async and
 * context-propagated execution boundaries using {@link Snapshot}.
 */
@Component
public final class TenantContextAccessor
        implements ThreadLocalAccessor<Snapshot> {

    public static final String KEY = "multi-tenant.context";

    @Override
    public @NonNull Object key() {
        return KEY;
    }

    @Override
    public @Nullable Snapshot getValue() {
        final Snapshot snapshot = TenantContext.capture();
        return snapshot.isEmpty() ? null : snapshot;
    }

    @Override
    public void setValue(final @NonNull Snapshot value) {
        TenantContext.restore(value);
    }

    @Override
    public void setValue() {
        TenantContext.clear();
    }
}
