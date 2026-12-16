package com.pranit.tenant.identity.internal.config;

import com.pranit.tenant.tenancy.api.TenantContext;
import com.pranit.tenant.tenancy.api.TenantVirtualExecutors;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.Executor;

/**
 * Provides a managed virtual-thread executor for parallel jOOQ analytical reporting queries
 * with automatic {@link TenantContext} propagation.
 */
@Configuration
public class IdentityAsyncConfiguration {

    /**
     * @return virtual-thread {@link Executor} propagating {@link TenantContext}
     */
    @Bean(name = "identityReportExecutor")
    public Executor identityReportExecutor() {
        return TenantVirtualExecutors.newContextPropagatingExecutor("jooq-report-");
    }
}
