package com.pranit.tenant.tenancy.internal.infrastructure.async;

import com.pranit.tenant.tenancy.api.TenantContext;
import io.micrometer.context.ContextRegistry;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.TaskDecorator;
import org.springframework.core.task.support.TaskExecutorAdapter;
import org.springframework.scheduling.annotation.EnableAsync;

import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

/**
 * Enables asynchronous tenant provisioning on Java 25 virtual threads with deterministic
 * {@link TenantContext} propagation and cleanup.
 */
@Configuration
@EnableAsync
@RequiredArgsConstructor
public class TenantAsyncConfig {

    private final TenantContextAccessor tenantContextAccessor;

    @PostConstruct
    public void registerContextAccessor() {
        ContextRegistry.getInstance().registerThreadLocalAccessor(tenantContextAccessor);
    }

    /**
     * Virtual-thread executor used for asynchronous schema creation and Flyway migrations.
     *
     * @return context-propagating {@link Executor}
     */
    @Bean(name = "provisioningExecutor")
    public Executor provisioningExecutor() {
        final TaskExecutorAdapter adapter = new TaskExecutorAdapter(
                Executors.newThreadPerTaskExecutor(
                        Thread.ofVirtual()
                                .name("tenant-provisioning-", 0)
                                .factory()
                )
        );
        adapter.setTaskDecorator(tenantContextTaskDecorator());
        return adapter;
    }

    private TaskDecorator tenantContextTaskDecorator() {
        return runnable -> {
            final UUID capturedTenant = TenantContext.getCurrentTenant();
            final String capturedSchema = TenantContext.getCurrentSchema();
            return () -> {
                try {
                    TenantContext.setCurrentTenant(capturedTenant);
                    TenantContext.setCurrentSchema(capturedSchema);
                    runnable.run();
                } finally {
                    TenantContext.clear();
                }
            };
        };
    }
}
