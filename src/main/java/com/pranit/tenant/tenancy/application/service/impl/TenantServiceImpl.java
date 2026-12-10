package com.pranit.tenant.tenancy.application.service.impl;

import com.pranit.tenant.shared.api.dto.PageResponse;
import com.pranit.tenant.shared.api.event.TenantProvisioningEvent;
import com.pranit.tenant.shared.api.exception.DuplicateTenantException;
import com.pranit.tenant.shared.api.exception.InvalidTenantStateException;
import com.pranit.tenant.shared.api.exception.TenantNotFoundException;
import com.pranit.tenant.tenancy.api.TenantContext;
import com.pranit.tenant.tenancy.api.TenantValidationService;
import com.pranit.tenant.tenancy.application.dto.TenantRegisterRequest;
import com.pranit.tenant.tenancy.application.dto.TenantResponse;
import com.pranit.tenant.tenancy.application.mapper.TenantMapper;
import com.pranit.tenant.tenancy.application.service.TenantProvisioningService;
import com.pranit.tenant.tenancy.application.service.TenantService;
import com.pranit.tenant.tenancy.internal.domain.entity.Tenant;
import com.pranit.tenant.tenancy.internal.domain.entity.TenantStatus;
import com.pranit.tenant.tenancy.internal.domain.repository.TenantRepository;
import com.pranit.tenant.tenancy.internal.infrastructure.cache.TenantStatusCache;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Default implementation of {@link TenantService} and {@link TenantValidationService}.
 *
 * <p>Operates against the {@code platform.tenants} registry and triggers asynchronous schema
 * provisioning only after transaction commit via {@link TransactionSynchronization}.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public final class TenantServiceImpl implements TenantService, TenantValidationService {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "companyName",
            "companyCode",
            "email",
            "status",
            "createdAt",
            "updatedAt"
    );

    private final TenantRepository tenantRepository;
    private final TenantMapper tenantMapper;
    private final PasswordEncoder passwordEncoder;
    private final TenantProvisioningService tenantProvisioningService;
    private final ApplicationEventPublisher eventPublisher;
    private final TenantStatusCache tenantStatusCache;

    @Override
    @Transactional
    public TenantResponse registerTenant(final TenantRegisterRequest request) {
        final String normalizedCode = request.companyCode().trim().toLowerCase(Locale.ROOT);
        final String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);

        if (tenantRepository.existsByCompanyCodeAndDeletedFalse(normalizedCode)) {
            throw new DuplicateTenantException(
                    "Company code '" + normalizedCode + "' is already registered.",
                    Map.of("companyCode", normalizedCode));
        }
        if (tenantRepository.existsByEmailAndDeletedFalse(normalizedEmail)) {
            throw new DuplicateTenantException(
                    "Organization email '" + normalizedEmail + "' is already registered.",
                    Map.of("email", normalizedEmail));
        }

        final String encodedPassword = passwordEncoder.encode(request.adminPassword());
        final Tenant saved = tenantRepository.save(tenantMapper.toEntity(request, encodedPassword));
        publishAfterCommit(TenantProvisioningEvent.Pending.builder()
                .tenantId(saved.getId())
                .schemaName(saved.getSchemaName())
                .message("Tenant registered in PENDING state awaiting platform admin approval")
                .build());

        log.info("Registered tenant in PENDING state: tenantId={}, companyCode={}",
                saved.getId(), saved.getCompanyCode());
        return tenantMapper.toResponse(saved);
    }

    @Override
    @Transactional
    public TenantResponse approveTenant(final UUID tenantId) {
        final int updated = tenantRepository.updateStatus(tenantId, TenantStatus.PENDING, TenantStatus.PROVISIONING);
        if (updated != 1) {
            final Tenant existing = findActiveTenant(tenantId);
            throw new InvalidTenantStateException(
                    "Only PENDING tenants can be approved (current status: " + existing.getStatus() + ").",
                    Map.of("tenantId", tenantId, "currentStatus", existing.getStatus()));
        }

        // Dispatch async provisioning only after the PROVISIONING status commits
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    tenantProvisioningService.provisionTenant(tenantId);
                }
            });
        } else {
            tenantProvisioningService.provisionTenant(tenantId);
        }

        final Tenant updatedTenant = findActiveTenant(tenantId);
        log.info("Tenant transitioned to PROVISIONING: tenantId={}", tenantId);
        return tenantMapper.toResponse(updatedTenant);
    }

    @Override
    @Transactional
    public TenantResponse activateTenant(final UUID tenantId) {
        final Tenant tenant = findActiveTenant(tenantId);
        if (tenant.getStatus() != TenantStatus.APPROVED
                && tenant.getStatus() != TenantStatus.SUSPENDED
                && tenant.getStatus() != TenantStatus.INACTIVE) {
            throw new InvalidTenantStateException(
                    "Tenant can only be activated from APPROVED, SUSPENDED, or INACTIVE.",
                    Map.of("tenantId", tenantId, "currentStatus", tenant.getStatus()));
        }
        tenant.setStatus(TenantStatus.ACTIVE);
        final Tenant activated = tenantRepository.save(tenant);
        tenantStatusCache.putActive(activated.getId(), true);
        publishAfterCommit(TenantProvisioningEvent.Activated.builder()
                .tenantId(activated.getId())
                .schemaName(activated.getSchemaName())
                .message("Tenant manually activated by platform admin and ready for resource access")
                .build());
        return tenantMapper.toResponse(activated);
    }

    @Override
    @Transactional
    public TenantResponse deactivateTenant(final UUID tenantId) {
        final Tenant tenant = findActiveTenant(tenantId);
        if (tenant.getStatus() != TenantStatus.ACTIVE) {
            throw new InvalidTenantStateException(
                    "Only ACTIVE tenants can be deactivated.",
                    Map.of("tenantId", tenantId, "currentStatus", tenant.getStatus()));
        }
        tenant.setStatus(TenantStatus.INACTIVE);
        tenantStatusCache.putActive(tenantId, false);
        return tenantMapper.toResponse(tenantRepository.save(tenant));
    }

    @Override
    @Transactional
    public TenantResponse suspendTenant(final UUID tenantId) {
        final Tenant tenant = findActiveTenant(tenantId);
        if (tenant.getStatus() != TenantStatus.ACTIVE && tenant.getStatus() != TenantStatus.INACTIVE) {
            throw new InvalidTenantStateException(
                    "Only ACTIVE or INACTIVE tenants can be suspended.",
                    Map.of("tenantId", tenantId, "currentStatus", tenant.getStatus()));
        }
        tenant.setStatus(TenantStatus.SUSPENDED);
        tenantStatusCache.putActive(tenantId, false);
        return tenantMapper.toResponse(tenantRepository.save(tenant));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<TenantResponse> findAllTenants(
            final int page, final int size, final String keyword,
            final String sortBy, final String sortDirection
    ) {
        final String safeSortBy = ALLOWED_SORT_FIELDS.contains(sortBy) ? sortBy : "createdAt";
        final Sort.Direction direction = "asc".equalsIgnoreCase(sortDirection) ? Sort.Direction.ASC : Sort.Direction.DESC;
        final Pageable pageable = PageRequest.of(page, size, Sort.by(direction, safeSortBy));
        final Page<Tenant> results = tenantRepository.findAll(TenantSpecification.searchKeyword(keyword), pageable);
        return PageResponse.from(results, tenantMapper::toResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public TenantResponse getCurrentTenant() {
        final UUID tenantId = TenantContext.requireCurrentTenant();
        return tenantMapper.toResponse(findActiveTenant(tenantId));
    }

    private Tenant findActiveTenant(final UUID tenantId) {
        return tenantRepository.findByIdAndDeletedFalse(tenantId)
                .orElseThrow(() -> new TenantNotFoundException("Tenant not found: " + tenantId, Map.of("tenantId", tenantId)));
    }

    private void publishAfterCommit(final TenantProvisioningEvent event) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    eventPublisher.publishEvent(event);
                }
            });
        } else {
            eventPublisher.publishEvent(event);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isTenantActive(final UUID tenantId) {
        return tenantStatusCache.getCachedActive(tenantId)
                .orElseGet(() -> {
                    final boolean active = tenantRepository.findByIdAndDeletedFalse(tenantId)
                            .map(t -> t.getStatus() == TenantStatus.ACTIVE)
                            .orElse(false);
                    tenantStatusCache.putActive(tenantId, active);
                    return active;
                });
    }
}
