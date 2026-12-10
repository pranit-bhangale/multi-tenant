package com.pranit.tenant.shared.api;

import java.util.UUID;

/**
 * Minimal authenticated user identity contract exposed across Spring Modulith modules
 * without coupling modules to Spring Security internals.
 */
public interface CurrentUser {

    /**
     * @return tenant-local user identifier
     */
    UUID userId();

    /**
     * @return owning tenant identifier
     */
    UUID tenantId();
}
