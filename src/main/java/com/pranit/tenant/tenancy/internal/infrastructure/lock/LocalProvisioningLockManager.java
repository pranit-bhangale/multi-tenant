package com.pranit.tenant.tenancy.internal.infrastructure.lock;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;

/**
 * In-JVM {@link ProvisioningLockManager} backed by {@link ReentrantLock} per tenant,
 * used in standalone unit tests and as a resilience fallback when Redis is not configured.
 */
public final class LocalProvisioningLockManager implements ProvisioningLockManager {

    private final ConcurrentHashMap<UUID, ReentrantLock> locks = new ConcurrentHashMap<>();

    @Override
    public Optional<LockHandle> tryAcquire(final UUID tenantId, final Duration timeout) throws InterruptedException {
        final ReentrantLock lock = locks.computeIfAbsent(tenantId, ignored -> new ReentrantLock());
        if (!lock.tryLock(timeout.toMillis(), TimeUnit.MILLISECONDS)) return Optional.empty();
        return Optional.of(() -> {
            lock.unlock();
            if (!lock.hasQueuedThreads()) locks.remove(tenantId, lock);
        });
    }
}
