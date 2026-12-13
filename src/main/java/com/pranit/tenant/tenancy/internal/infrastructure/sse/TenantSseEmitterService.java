package com.pranit.tenant.tenancy.internal.infrastructure.sse;

import com.pranit.tenant.shared.api.event.TenantProvisioningEvent;
import com.pranit.tenant.shared.api.exception.InvalidDomainRequestException;
import com.pranit.tenant.tenancy.api.TenantProvisioningStream;
import com.pranit.tenant.tenancy.api.TenantSchemaResolver;
import com.pranit.tenant.tenancy.api.TenantSchemaResolver.ResolvedTenant;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Production-hardened Server-Sent Events ({@link SseEmitter}) registry with:
 * <ul>
 *   <li>Per-subscription-key {@link ReentrantLock} serializing initial snapshot replay,
 *       live {@link TenantProvisioningEvent} dispatch, and heartbeat frames.</li>
 *   <li>Bounded subscriber limit ({@value #MAX_SUBSCRIBERS_PER_KEY}) per key to prevent memory exhaustion.</li>
 *   <li>Periodic 25-second {@code HEARTBEAT} pings pruning stale emitters across proxies.</li>
 * </ul>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public final class TenantSseEmitterService implements TenantProvisioningStream {

    private static final long EMITTER_TIMEOUT_MS = 10 * 60 * 1000L;
    private static final int MAX_SUBSCRIBERS_PER_KEY = 100;
    private static final String ALL_KEY = "*";

    private final TenantSchemaResolver tenantSchemaResolver;
    private final Map<String, List<SseEmitter>> emittersByKey = new ConcurrentHashMap<>();
    private final Map<String, ReentrantLock> keyLocks = new ConcurrentHashMap<>();

    @Override
    public SseEmitter subscribe(final UUID tenantId) {
        final String key = tenantId.toString();
        final ReentrantLock lock = lockFor(key);
        lock.lock();
        try {
            final SseEmitter emitter = registerEmitter(key);
            sendCurrentStatusSnapshot(tenantId, emitter);
            return emitter;
        } finally {
            lock.unlock();
            cleanupLockIfUnused(key, lock);
        }
    }

    @Override
    public SseEmitter subscribeAll() {
        final ReentrantLock lock = lockFor(ALL_KEY);
        lock.lock();
        try {
            return registerEmitter(ALL_KEY);
        } finally {
            lock.unlock();
        }
    }

    private ReentrantLock lockFor(final String key) {
        return keyLocks.computeIfAbsent(key, ignored -> new ReentrantLock());
    }

    private SseEmitter registerEmitter(final String key) {
        final List<SseEmitter> list = emittersByKey.computeIfAbsent(key, ignored -> new CopyOnWriteArrayList<>());
        if (list.size() >= MAX_SUBSCRIBERS_PER_KEY) {
            throw new InvalidDomainRequestException(
                    "Maximum concurrent SSE subscribers reached for subscription key: " + key);
        }

        final SseEmitter emitter = new SseEmitter(EMITTER_TIMEOUT_MS);
        list.add(emitter);

        final Runnable cleanup = () -> removeEmitter(key, emitter);
        emitter.onCompletion(cleanup);
        emitter.onTimeout(() -> {
            emitter.complete();
            cleanup.run();
        });
        emitter.onError(_ -> cleanup.run());

        try {
            emitter.send(SseEmitter.event()
                    .name("CONNECTED")
                    .data(Map.of("subscription", key, "status", "listening")));
        } catch (final IOException ex) {
            cleanup.run();
        }
        return emitter;
    }

    private void sendCurrentStatusSnapshot(final UUID tenantId, final SseEmitter emitter) {
        try {
            final ResolvedTenant resolved = tenantSchemaResolver.resolveByTenantId(tenantId);
            final TenantProvisioningEvent snapshot = switch (resolved.status()) {
                case "PENDING" -> TenantProvisioningEvent.Pending.builder()
                        .tenantId(tenantId)
                        .schemaName(resolved.schemaName())
                        .message("Tenant is PENDING platform admin approval")
                        .build();
                case "PROVISIONING" -> TenantProvisioningEvent.Started.builder()
                        .tenantId(tenantId)
                        .schemaName(resolved.schemaName())
                        .message("Tenant provisioning is currently in progress")
                        .build();
                case "APPROVED" -> TenantProvisioningEvent.Completed.builder()
                        .tenantId(tenantId)
                        .schemaName(resolved.schemaName())
                        .message("Tenant is APPROVED and awaiting manual activation")
                        .build();
                case "ACTIVE" -> TenantProvisioningEvent.Activated.builder()
                        .tenantId(tenantId)
                        .schemaName(resolved.schemaName())
                        .message("Tenant is ACTIVE and accessible")
                        .build();
                default -> null;
            };
            if (snapshot != null) {
                emitter.send(SseEmitter.event()
                        .id(snapshot.tenantId() + ":" + snapshot.stage())
                        .name(snapshot.stage())
                        .data(snapshot));
                if (snapshot instanceof TenantProvisioningEvent.Activated) {
                    emitter.complete();
                    removeEmitter(tenantId.toString(), emitter);
                }
            }
        } catch (final Exception ex) {
            log.debug("Could not emit initial status snapshot for tenantId={}: {}", tenantId, ex.getMessage());
        }
    }

    private void cleanupLockIfUnused(final String key, final ReentrantLock lock) {
        if (!ALL_KEY.equals(key) && !emittersByKey.containsKey(key) && !lock.hasQueuedThreads()) {
            keyLocks.remove(key, lock);
        }
    }

    private void removeEmitter(final String key, final SseEmitter emitter) {
        final List<SseEmitter> list = emittersByKey.get(key);
        if (list != null) {
            list.remove(emitter);
            if (list.isEmpty()) emittersByKey.remove(key, list);
        }
    }

    /**
     * Dispatches a provisioning lifecycle event to local SSE subscribers for the tenant and {@code *}.
     */
    public void dispatchEvent(final TenantProvisioningEvent event) {
        dispatchToKey(event.tenantId().toString(), event);
        dispatchToKey(ALL_KEY, event);
    }

    private void dispatchToKey(final String key, final TenantProvisioningEvent event) {
        final ReentrantLock lock = lockFor(key);
        lock.lock();
        try {
            final List<SseEmitter> subscribers = emittersByKey.get(key);
            if (subscribers == null || subscribers.isEmpty()) {
                return;
            }
            final boolean terminal = event instanceof TenantProvisioningEvent.Activated
                    || event instanceof TenantProvisioningEvent.Failed;

            for (final SseEmitter emitter : subscribers) {
                try {
                    emitter.send(SseEmitter.event()
                            .id(event.tenantId() + ":" + event.stage())
                            .name(event.stage())
                            .data(event));
                    if (terminal && !ALL_KEY.equals(key)) {
                        emitter.complete();
                        removeEmitter(key, emitter);
                    }
                } catch (final IOException | IllegalStateException ex) {
                    log.debug("Removing closed SSE emitter for key={}", key);
                    removeEmitter(key, emitter);
                }
            }
        } finally {
            lock.unlock();
            cleanupLockIfUnused(key, lock);
        }
    }

    /**
     * Emits periodic SSE heartbeats to keep connections alive behind reverse proxies
     * and eagerly removes disconnected clients.
     */
    @Scheduled(fixedRate = 25_000L)
    public void sendHeartbeats() {
        final Instant now = Instant.now();
        final Set<String> keys = Set.copyOf(emittersByKey.keySet());
        for (final String key : keys) {
            final ReentrantLock lock = lockFor(key);
            lock.lock();
            try {
                final List<SseEmitter> subscribers = emittersByKey.get(key);
                if (subscribers == null || subscribers.isEmpty()) continue;
                for (final SseEmitter emitter : subscribers) {
                    try {
                        emitter.send(SseEmitter.event()
                                .name("HEARTBEAT")
                                .data(Map.of("timestamp", now)));
                    } catch (final IOException | IllegalStateException ex) {
                        removeEmitter(key, emitter);
                    }
                }
            } finally {
                lock.unlock();
                cleanupLockIfUnused(key, lock);
            }
        }
    }
}
