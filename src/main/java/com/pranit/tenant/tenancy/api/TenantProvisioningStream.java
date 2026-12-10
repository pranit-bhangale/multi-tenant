package com.pranit.tenant.tenancy.api;

import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.UUID;

/**
 * Contract for subscribing to real-time Server-Sent Events (SSE) emitted during tenant provisioning.
 */
public interface TenantProvisioningStream {

    /**
     * Opens an SSE stream filtered to provisioning lifecycle events for a specific tenant.
     *
     * @param tenantId target tenant UUID
     * @return active {@link SseEmitter}
     */
    SseEmitter subscribe(UUID tenantId);

    /**
     * Opens a global SSE stream receiving provisioning lifecycle events across all tenants.
     *
     * @return active {@link SseEmitter}
     */
    SseEmitter subscribeAll();
}
