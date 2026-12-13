package com.pranit.tenant.tenancy.internal.infrastructure.sse;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Enables Spring scheduling for SSE emitter heartbeat maintenance inside the tenancy module.
 */
@Configuration
@EnableScheduling
public class TenancySchedulingConfiguration {
}
