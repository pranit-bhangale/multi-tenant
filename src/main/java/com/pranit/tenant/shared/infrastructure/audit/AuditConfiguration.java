package com.pranit.tenant.shared.infrastructure.audit;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

/**
 * Enables Spring Data JPA auditing backed by {@link ApplicationAuditAware}.
 */
@Configuration
@EnableJpaAuditing(auditorAwareRef = "applicationAuditAware")
public class AuditConfiguration {
}
