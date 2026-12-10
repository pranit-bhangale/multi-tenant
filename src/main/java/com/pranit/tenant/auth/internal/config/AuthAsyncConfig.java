package com.pranit.tenant.auth.internal.config;

import com.pranit.tenant.tenancy.api.TenantContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.support.TaskExecutorAdapter;

import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

/**
 * Provides a context-propagating Java 25 virtual-thread executor for concurrent auth
 * operations such as parallel access + refresh token revocation on logout.
 */
@Configuration
public class AuthAsyncConfig {

    /**
     * @return virtual-thread {@link Executor} propagating {@link TenantContext}
     */
    @Bean(name = "authVirtualExecutor")
    public Executor authVirtualExecutor() {
        final TaskExecutorAdapter adapter =
                new TaskExecutorAdapter(Executors
                        .newThreadPerTaskExecutor(Thread
                                .ofVirtual()
                                .name("auth-vt-", 0)
                                .factory()));
        adapter.setTaskDecorator(runnable -> {
            final UUID tenantId = TenantContext.getCurrentTenant();
            final String schema = TenantContext.getCurrentSchema();
            return () -> {
                try {
                    TenantContext.setCurrentTenant(tenantId);
                    TenantContext.setCurrentSchema(schema);
                    runnable.run();
                } finally {
                    TenantContext.clear();
                }
            };
        });
        return adapter;
    }
}
