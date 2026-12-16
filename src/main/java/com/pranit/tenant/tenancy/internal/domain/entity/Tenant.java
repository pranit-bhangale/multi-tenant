package com.pranit.tenant.tenancy.internal.domain.entity;

import com.pranit.tenant.shared.api.exception.InvalidTenantStateException;
import com.pranit.tenant.shared.infrastructure.audit.Auditable;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.util.Map;
import java.util.UUID;

/**
 * Platform-level tenant registry entity persisted in {@code platform.tenants}.
 *
 * <p>Captures organization identity, target PostgreSQL schema name ({@code tenant_<companyCode>}),
 * lifecycle state transitions, and initial administrator credentials migrated into the tenant
 * schema upon approval.</p>
 */
@Entity
@Table(name = "tenants", schema = "platform")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class Tenant extends Auditable {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "company_name", nullable = false)
    private String companyName;

    @Column(name = "company_code", nullable = false, unique = true, length = 50)
    private String companyCode;

    @Column(name = "schema_name", nullable = false, unique = true, length = 64)
    private String schemaName;

    @Column(name = "email", nullable = false, unique = true)
    private String email;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private TenantStatus status = TenantStatus.PENDING;

    @Column(name = "deleted", nullable = false)
    @Builder.Default
    private boolean deleted = false;

    @Column(name = "admin_username", nullable = false, length = 100)
    private String adminUsername;

    @Column(name = "admin_email", nullable = false)
    private String adminEmail;

    @Column(name = "admin_password")
    private String adminPassword;

    /**
     * Transitions this tenant to {@code target} enforcing the {@link TenantStatus} state machine.
     *
     * @param target desired lifecycle status
     * @throws InvalidTenantStateException if the transition is not permitted from the current state
     */
    public void transitionTo(final TenantStatus target) {
        if (!status.canTransitionTo(target)) {
            throw new InvalidTenantStateException(
                    "Invalid tenant state transition from " + status + " to " + target + ".",
                    Map.of(
                            "tenantId", id != null ? id : "unassigned",
                            "currentStatus", status,
                            "targetStatus", target
                    )
            );
        }
        this.status = target;
    }
}
