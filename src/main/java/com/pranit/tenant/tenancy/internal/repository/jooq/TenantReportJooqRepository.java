package com.pranit.tenant.tenancy.internal.repository.jooq;

import com.pranit.tenant.tenancy.application.dto.TenantReportResponse.StatusBreakdownRow;
import com.pranit.tenant.tenancy.application.dto.TenantReportResponse.TenantSummaryRow;
import com.pranit.tenant.tenancy.internal.domain.entity.TenantStatus;
import lombok.RequiredArgsConstructor;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Record;
import org.jooq.Table;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.jooq.impl.DSL.count;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.table;

/**
 * jOOQ analytical reporting repository querying {@code platform.tenants} for single-pass
 * status aggregations and tenant governance exports.
 */
@Repository
@RequiredArgsConstructor
public final class TenantReportJooqRepository {

    private static final Table<Record> TENANTS = table("tenants").as("t");

    private static final Field<UUID> T_ID = field("t.tenant_id", UUID.class);
    private static final Field<String> T_COMPANY_NAME = field("t.company_name", String.class);
    private static final Field<String> T_COMPANY_CODE = field("t.company_code", String.class);
    private static final Field<String> T_SCHEMA_NAME = field("t.schema_name", String.class);
    private static final Field<String> T_EMAIL = field("t.email", String.class);
    private static final Field<String> T_STATUS = field("t.status", String.class);
    private static final Field<Boolean> T_DELETED = field("t.deleted", Boolean.class);
    private static final Field<String> T_ADMIN_USERNAME = field("t.admin_username", String.class);
    private static final Field<String> T_ADMIN_EMAIL = field("t.admin_email", String.class);
    private static final Field<OffsetDateTime> T_CREATED_AT = field("t.created_at", OffsetDateTime.class);
    private static final Field<OffsetDateTime> T_UPDATED_AT = field("t.updated_at", OffsetDateTime.class);

    private final DSLContext dsl;

    /**
     * Computes all platform tenant lifecycle counts in a single filtered aggregation pass.
     */
    public TenantMetrics fetchTenantMetrics() {
        final Field<Integer> totalField = count().filterWhere(T_DELETED.isFalse()).as("total_tenants");
        final Field<Integer> activeField = count().filterWhere(T_DELETED.isFalse().and(T_STATUS.eq("ACTIVE"))).as("active_tenants");
        final Field<Integer> pendingField = count().filterWhere(T_DELETED.isFalse().and(T_STATUS.eq("PENDING"))).as("pending_tenants");
        final Field<Integer> provisioningField = count().filterWhere(T_DELETED.isFalse().and(T_STATUS.eq("PROVISIONING"))).as("provisioning_tenants");
        final Field<Integer> approvedField = count().filterWhere(T_DELETED.isFalse().and(T_STATUS.eq("APPROVED"))).as("approved_tenants");
        final Field<Integer> suspendedField = count().filterWhere(T_DELETED.isFalse().and(T_STATUS.eq("SUSPENDED"))).as("suspended_tenants");
        final Field<Integer> inactiveField = count().filterWhere(T_DELETED.isFalse().and(T_STATUS.eq("INACTIVE"))).as("inactive_tenants");
        final Field<Integer> deletedField = count().filterWhere(T_DELETED.isTrue()).as("deleted_tenants");

        final Record summary = dsl
                .select(totalField, activeField, pendingField, provisioningField,
                        approvedField, suspendedField, inactiveField, deletedField)
                .from(TENANTS)
                .fetchOne();
        if (summary == null) {
            return new TenantMetrics(0, 0, 0, 0, 0, 0, 0, 0);
        }
        return new TenantMetrics(
                summary.get(totalField, Long.class),
                summary.get(activeField, Long.class),
                summary.get(pendingField, Long.class),
                summary.get(provisioningField, Long.class),
                summary.get(approvedField, Long.class),
                summary.get(suspendedField, Long.class),
                summary.get(inactiveField, Long.class),
                summary.get(deletedField, Long.class)
        );
    }

    /**
     * Aggregates non-deleted tenant counts grouped by lifecycle status.
     */
    public List<StatusBreakdownRow> fetchStatusBreakdown() {
        final Field<Integer> statusCountField = count().as("status_count");
        return dsl
                .select(T_STATUS, statusCountField)
                .from(TENANTS)
                .where(T_DELETED.isFalse())
                .groupBy(T_STATUS)
                .orderBy(T_STATUS.asc())
                .fetch(record -> StatusBreakdownRow.builder()
                        .status(TenantStatus.valueOf(record.get(T_STATUS)))
                        .count(record.get(statusCountField, Long.class))
                        .build());
    }

    /**
     * Fetches tenant governance summary rows ordered by creation time descending.
     */
    public List<TenantSummaryRow> fetchTenantSummaries(final boolean includeDeleted) {
        var query = dsl
                .select(T_ID, T_COMPANY_NAME, T_COMPANY_CODE, T_SCHEMA_NAME, T_EMAIL, T_STATUS,
                        T_DELETED, T_ADMIN_USERNAME, T_ADMIN_EMAIL, T_CREATED_AT, T_UPDATED_AT)
                .from(TENANTS);
        if (!includeDeleted) {
            query.where(T_DELETED.isFalse());
        }
        return query
                .orderBy(T_CREATED_AT.desc())
                .fetch(record -> TenantSummaryRow.builder()
                        .tenantId(record.get(T_ID))
                        .companyName(record.get(T_COMPANY_NAME))
                        .companyCode(record.get(T_COMPANY_CODE))
                        .schemaName(record.get(T_SCHEMA_NAME))
                        .email(record.get(T_EMAIL))
                        .status(TenantStatus.valueOf(record.get(T_STATUS)))
                        .deleted(Boolean.TRUE.equals(record.get(T_DELETED)))
                        .adminUsername(record.get(T_ADMIN_USERNAME))
                        .adminEmail(record.get(T_ADMIN_EMAIL))
                        .createdAt(toInstant(record.get(T_CREATED_AT)))
                        .updatedAt(toInstant(record.get(T_UPDATED_AT)))
                        .build());
    }

    private Instant toInstant(final OffsetDateTime odt) {
        return odt != null ? odt.toInstant() : null;
    }

    public record TenantMetrics(
            long total,
            long active,
            long pending,
            long provisioning,
            long approved,
            long suspended,
            long inactive,
            long deleted
    ) {
    }
}
