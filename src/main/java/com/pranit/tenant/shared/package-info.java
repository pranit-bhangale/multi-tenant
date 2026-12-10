/**
 * Open shared module providing cross-cutting contracts, DTO wrappers, domain events,
 * sealed domain exceptions, RFC 9457 {@code ProblemDetail} handling, and JPA auditing.
 */
@ApplicationModule(
        type = ApplicationModule.Type.OPEN,
        displayName = "Shared"
)
package com.pranit.tenant.shared;

import org.springframework.modulith.ApplicationModule;
