package com.pranit.tenant.tenancy.application.service.impl;

import com.pranit.tenant.shared.api.exception.TenantNotFoundException;
import com.pranit.tenant.shared.api.exception.TenantProvisioningException;
import com.pranit.tenant.tenancy.internal.domain.entity.Tenant;
import com.pranit.tenant.tenancy.internal.domain.entity.TenantStatus;
import com.pranit.tenant.tenancy.internal.domain.repository.TenantRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.UUID;

/**
 * Provides explicit {@code REQUIRES_NEW} transaction boundaries for asynchronous provisioning
 * reads and {@code @Modifying} status transitions so Hibernate/Spring Data JPA never executes
 * state updates without an active transaction.
 */
@Service
@RequiredArgsConstructor
public class TenantProvisioningTransactionService {

    private final TenantRepository tenantRepository;

    @Transactional(readOnly = true, propagation = Propagation.REQUIRES_NEW)
    public Tenant loadActiveTenant(final UUID tenantId) {
        return tenantRepository.findByIdAndDeletedFalse(tenantId)
                .orElseThrow(() -> new TenantNotFoundException("Tenant not found: " + tenantId));
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markApprovedAndClearAdminPassword(final UUID tenantId, final String schemaName) {
        final int updated = tenantRepository.markApprovedAndClearAdminPassword(tenantId);
        if (updated != 1) {
            throw new TenantProvisioningException(
                    "Failed to transition tenant " + tenantId + " from PROVISIONING to APPROVED",
                    Map.of("tenantId", tenantId, "schemaName", schemaName),
                    null
            );
        }
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void resetStatusToPending(final UUID tenantId) {
        tenantRepository.updateStatus(tenantId, TenantStatus.PROVISIONING, TenantStatus.PENDING);
    }
}
