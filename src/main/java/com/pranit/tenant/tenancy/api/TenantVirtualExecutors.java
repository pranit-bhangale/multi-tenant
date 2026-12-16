package com.pranit.tenant.tenancy.api;

import org.springframework.core.task.support.TaskExecutorAdapter;

import java.util.Objects;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

/**
 * Factory creating Java 25 virtual-thread {@link Executor} instances that deterministically
 * propagate and clean up {@link TenantContext} across asynchronous boundaries.
 */
public final class TenantVirtualExecutors {

    private TenantVirtualExecutors() {
    }

    /**
     * Creates a named virtual-thread {@link Executor} decorated with
     * {@link TenantContext#wrapWithCurrentContext(Runnable)}.
     *
     * @param threadNamePrefix virtual thread name prefix (e.g. {@code "tenant-provisioning-"})
     * @return context-propagating {@link Executor}
     */
    public static Executor newContextPropagatingExecutor(final String threadNamePrefix) {
        if (threadNamePrefix == null || threadNamePrefix.isBlank()) {
            throw new IllegalArgumentException("threadNamePrefix must not be blank");
        }
        final TaskExecutorAdapter adapter = new TaskExecutorAdapter(Executors
                .newThreadPerTaskExecutor(Thread
                        .ofVirtual()
                        .name(Objects.requireNonNull(threadNamePrefix), 0)
                        .factory())
        );
        adapter.setTaskDecorator(TenantContext::wrapWithCurrentContext);
        return adapter;
    }
}
