package com.pranit.tenant.tenancy.internal.infrastructure.lock;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

/**
 * Strategy interface for acquiring and releasing per-tenant provisioning locks across
 * single-node or multi-instance deployments.
 */
public interface ProvisioningLockManager {

    /**
     * Attempts to acquire an exclusive provisioning lock for {@code tenantId} within {@code timeout}.
     *
     * @param tenantId target tenant identifier
     * @param timeout  maximum wait time before giving up
     * @return {@link LockHandle} if acquired, or empty if timed out
     * @throws InterruptedException if interrupted while waiting
     */
    Optional<LockHandle> tryAcquire(UUID tenantId, Duration timeout) throws InterruptedException;

    /**
     * Auto-closeable handle releasing the acquired lock deterministically.
     */
    @FunctionalInterface
    interface LockHandle extends AutoCloseable {
        @Override
        void close();
    }
}
