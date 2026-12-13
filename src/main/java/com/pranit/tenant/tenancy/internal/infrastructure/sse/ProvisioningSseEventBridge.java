package com.pranit.tenant.tenancy.internal.infrastructure.sse;

import com.pranit.tenant.shared.api.event.TenantProvisioningEvent;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.event.EventListener;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.UUID;

/**
 * Bridges JVM-local {@link TenantProvisioningEvent} publications across horizontally scaled
 * nodes via Redis Pub/Sub, falling back to local SSE dispatch when Redis is unavailable.
 */
@Slf4j
@Component
public final class ProvisioningSseEventBridge {

    public static final String CHANNEL = "tenant:provisioning:events";

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final TenantSseEmitterService sseEmitterService;
    private final @Nullable StringRedisTemplate redisTemplate;

    @Autowired
    public ProvisioningSseEventBridge(
            final TenantSseEmitterService sseEmitterService,
            final ObjectProvider<StringRedisTemplate> redisTemplateProvider
    ) {
        this(sseEmitterService, redisTemplateProvider.getIfAvailable());
    }

    public ProvisioningSseEventBridge(
            final TenantSseEmitterService sseEmitterService,
            final @Nullable StringRedisTemplate redisTemplate
    ) {
        this.sseEmitterService = sseEmitterService;
        this.redisTemplate = redisTemplate;
    }

    @EventListener
    public void onProvisioningEvent(final TenantProvisioningEvent event) {
        if (redisTemplate != null) {
            try {
                final String payload = serialize(event);
                redisTemplate.convertAndSend(CHANNEL, payload);
                return;
            } catch (final RuntimeException ex) {
                log.warn("Redis SSE Pub/Sub publish failed; falling back to local dispatch for tenantId={}: {}",
                        event.tenantId(), ex.getMessage());
            }
        }
        sseEmitterService.dispatchEvent(event);
    }

    String serialize(final TenantProvisioningEvent event) {
        final String reason = (event instanceof TenantProvisioningEvent.Failed failed) ? failed.reason() : null;
        final WireEvent wire = new WireEvent(
                event.stage(),
                event.tenantId(),
                event.schemaName(),
                event.message(),
                reason,
                event.occurredAt()
        );
        return JSON.writeValueAsString(wire);
    }

    /**
     * Receives serialized events broadcast on {@value #CHANNEL} and dispatches them to
     * connected SSE emitters on this instance.
     */
    public void onRedisMessage(final String jsonPayload) {
        try {
            final TenantProvisioningEvent event = deserialize(jsonPayload);
            if (event != null) sseEmitterService.dispatchEvent(event);
        } catch (final RuntimeException ex) {
            log.warn("Ignoring malformed Redis SSE payload: {}", ex.getMessage());
        }
    }

    TenantProvisioningEvent deserialize(final String jsonPayload) {
        final WireEvent wire = JSON.readValue(jsonPayload, WireEvent.class);
        return switch (wire.stage()) {
            case "PENDING" -> TenantProvisioningEvent.Pending.builder()
                    .tenantId(wire.tenantId())
                    .schemaName(wire.schemaName())
                    .message(wire.message())
                    .occurredAt(wire.occurredAt())
                    .build();
            case "PROVISIONING_STARTED" -> TenantProvisioningEvent.Started.builder()
                    .tenantId(wire.tenantId())
                    .schemaName(wire.schemaName())
                    .message(wire.message())
                    .occurredAt(wire.occurredAt())
                    .build();
            case "SCHEMA_CREATED" -> TenantProvisioningEvent.SchemaCreated.builder()
                    .tenantId(wire.tenantId())
                    .schemaName(wire.schemaName())
                    .message(wire.message())
                    .occurredAt(wire.occurredAt())
                    .build();
            case "MIGRATIONS_APPLIED" -> TenantProvisioningEvent.MigrationsApplied.builder()
                    .tenantId(wire.tenantId())
                    .schemaName(wire.schemaName())
                    .message(wire.message())
                    .occurredAt(wire.occurredAt())
                    .build();
            case "ROLES_SEEDED" -> TenantProvisioningEvent.RolesSeeded.builder()
                    .tenantId(wire.tenantId())
                    .schemaName(wire.schemaName())
                    .message(wire.message())
                    .occurredAt(wire.occurredAt())
                    .build();
            case "ADMIN_MIGRATED" -> TenantProvisioningEvent.AdminMigrated.builder()
                    .tenantId(wire.tenantId())
                    .schemaName(wire.schemaName())
                    .message(wire.message())
                    .occurredAt(wire.occurredAt())
                    .build();
            case "APPROVED" -> TenantProvisioningEvent.Completed.builder()
                    .tenantId(wire.tenantId())
                    .schemaName(wire.schemaName())
                    .message(wire.message())
                    .occurredAt(wire.occurredAt())
                    .build();
            case "ACTIVE" -> TenantProvisioningEvent.Activated.builder()
                    .tenantId(wire.tenantId())
                    .schemaName(wire.schemaName())
                    .message(wire.message())
                    .occurredAt(wire.occurredAt())
                    .build();
            case "PROVISIONING_FAILED" -> TenantProvisioningEvent.Failed.builder()
                    .tenantId(wire.tenantId())
                    .schemaName(wire.schemaName())
                    .message(wire.message())
                    .reason(wire.reason())
                    .occurredAt(wire.occurredAt())
                    .build();
            default -> {
                log.debug("Ignored unknown SSE wire stage '{}'", wire.stage());
                yield null;
            }
        };
    }

    private record WireEvent(
            String stage,
            UUID tenantId,
            String schemaName,
            String message,
            String reason,
            Instant occurredAt
    ) {
    }
}
