package com.pranit.tenant.auth.internal.config;

import com.pranit.tenant.tenancy.api.TenantContext;
import com.pranit.tenant.tenancy.api.TenantVirtualExecutors;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.Executor;

/**
 * Provides a context-propagating Java 25 virtual-thread executor for concurrent auth
 * operations such as parallel access + refresh token revocation on logout and reuse detection.
 */
@Configuration
public class AuthAsyncConfiguration {

    /**
     * @return virtual-thread {@link Executor} propagating {@link TenantContext}
     */
    @Bean(name = "authVirtualExecutor")
    public Executor authVirtualExecutor() {
        return TenantVirtualExecutors.newContextPropagatingExecutor("auth-vt-");
    }
}
