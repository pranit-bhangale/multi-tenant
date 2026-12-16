package com.pranit.tenant.tenancy.internal.infrastructure.async;

import com.pranit.tenant.tenancy.api.TenantContext;
import com.pranit.tenant.tenancy.api.TenantVirtualExecutors;
import io.micrometer.context.ContextRegistry;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;

import java.util.concurrent.Executor;

/**
 * Enables asynchronous tenant provisioning on Java 25 virtual threads with deterministic
 * {@link TenantContext} propagation and cleanup.
 */
@Configuration
@EnableAsync
@RequiredArgsConstructor
public class TenantAsyncConfiguration {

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
        return TenantVirtualExecutors.newContextPropagatingExecutor("tenant-provisioning-");
    }
}
