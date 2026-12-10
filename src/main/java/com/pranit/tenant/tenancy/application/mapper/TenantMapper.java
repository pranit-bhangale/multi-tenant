package com.pranit.tenant.tenancy.application.mapper;

import com.pranit.tenant.notification.api.EmailRouter;
import com.pranit.tenant.tenancy.application.dto.TenantRegisterRequest;
import com.pranit.tenant.tenancy.application.dto.TenantResponse;
import com.pranit.tenant.tenancy.internal.domain.entity.Tenant;
import com.pranit.tenant.tenancy.internal.domain.entity.TenantStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Locale;

/**
 * Maps between {@link Tenant} persistence entities and immutable record DTOs.
 */
@Component
@RequiredArgsConstructor
public final class TenantMapper {

    private final EmailRouter emailRouter;

    /**
     * Converts a validated {@link TenantRegisterRequest} into a {@code PENDING} {@link Tenant} entity.
     */
    public Tenant toEntity(final TenantRegisterRequest request, final String encodedPassword) {
        final String normalizedCode = request.companyCode().trim().toLowerCase(Locale.ROOT);
        return Tenant.builder()
                .companyName(request.companyName().trim())
                .companyCode(normalizedCode)
                .schemaName("tenant_" + normalizedCode)
                .email(request.email().trim().toLowerCase(Locale.ROOT))
                .status(TenantStatus.PENDING)
                .deleted(false)
                .adminUsername(request.adminUsername().trim())
                .adminEmail(request.adminEmail().trim().toLowerCase(Locale.ROOT))
                .adminPassword(encodedPassword)
                .build();
    }

    /**
     * Maps a {@link Tenant} entity to its {@link TenantResponse} DTO representation,
     * exposing client login and registration links only once the tenant is {@code ACTIVE}.
     */
    public TenantResponse toResponse(final Tenant tenant) {
        final boolean active = tenant.getStatus() == TenantStatus.ACTIVE;

        return TenantResponse.builder()
                .tenantId(tenant.getId())
                .companyName(tenant.getCompanyName())
                .companyCode(tenant.getCompanyCode())
                .schemaName(tenant.getSchemaName())
                .email(tenant.getEmail())
                .status(tenant.getStatus())
                .adminUsername(tenant.getAdminUsername())
                .adminEmail(tenant.getAdminEmail())
                .loginLink(active ? emailRouter.buildLoginLink(tenant.getCompanyCode()) : null)
                .registrationLink(active ? emailRouter.buildRegistrationLink(tenant.getCompanyCode()) : null)
                .version(tenant.getVersion())
                .createdAt(tenant.getCreatedAt())
                .updatedAt(tenant.getUpdatedAt())
                .build();
    }
}
