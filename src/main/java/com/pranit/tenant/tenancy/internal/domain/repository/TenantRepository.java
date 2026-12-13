package com.pranit.tenant.tenancy.internal.domain.repository;

import com.pranit.tenant.tenancy.internal.domain.entity.Tenant;
import com.pranit.tenant.tenancy.internal.domain.entity.TenantStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Spring Data JPA repository for {@link Tenant} records stored in {@code platform.tenants}.
 */
public interface TenantRepository extends JpaRepository<Tenant, UUID>, JpaSpecificationExecutor<Tenant> {

    boolean existsByCompanyCodeAndDeletedFalse(String companyCode);

    boolean existsByEmailAndDeletedFalse(String email);

    Optional<Tenant> findByIdAndDeletedFalse(UUID id);

    List<Tenant> findAllByDeletedFalseAndStatusIn(Collection<TenantStatus> statuses);

    /**
     * Atomically transitions a tenant's status using an optimistic compare-and-set predicate
     * to prevent concurrent double-provisioning or invalid state jumps.
     *
     * @param tenantId target tenant UUID
     * @param expected expected current status
     * @param target   desired new status
     * @return number of rows updated ({@code 1} if transition succeeded, {@code 0} otherwise)
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE Tenant t
            SET t.status = :target,
                t.version = t.version + 1,
                t.updatedAt = CURRENT_TIMESTAMP
            WHERE t.id = :tenantId
              AND t.status = :expected
              AND t.deleted = false
            """)
    int updateStatus(
            @Param("tenantId") UUID tenantId,
            @Param("expected") TenantStatus expected,
            @Param("target") TenantStatus target
    );

    /**
     * Atomically transitions a tenant to {@code APPROVED} and scrubs the temporary initial
     * administrator password hash once migrated into the tenant schema.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE Tenant t
            SET t.status = com.pranit.tenant.tenancy.internal.domain.entity.TenantStatus.APPROVED,
                t.adminPassword = NULL,
                t.version = t.version + 1,
                t.updatedAt = CURRENT_TIMESTAMP
            WHERE t.id = :tenantId
              AND t.status = com.pranit.tenant.tenancy.internal.domain.entity.TenantStatus.PROVISIONING
              AND t.deleted = false
            """)
    int markApprovedAndClearAdminPassword(@Param("tenantId") UUID tenantId);
}
