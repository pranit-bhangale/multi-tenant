package com.pranit.tenant.identity.internal.repository.jooq;

import com.pranit.tenant.identity.application.dto.TenantRbacReportResponse;
import com.pranit.tenant.identity.application.dto.TenantRbacReportResponse.RoleBreakdownRow;
import com.pranit.tenant.identity.application.dto.TenantRbacReportResponse.UserAccessRow;
import lombok.RequiredArgsConstructor;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Record;
import org.jooq.Table;
import org.jooq.impl.DSL;
import org.springframework.stereotype.Repository;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.jooq.impl.DSL.count;
import static org.jooq.impl.DSL.countDistinct;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.table;

/**
 * jOOQ analytical reporting repository executing multi-table RBAC aggregation queries
 * inside the active tenant schema.
 *
 * <p>Uses unqualified table names so {@code JooqTenantConfiguration} ({@code renderSchema = false})
 * and {@code TenantAwareDataSource} route every query strictly through the active tenant's
 * PostgreSQL {@code search_path} without cross-tenant leakage or N+1 queries.</p>
 */
@Repository
@RequiredArgsConstructor
public final class IdentityReportJooqRepository {

    private static final Table<Record> USERS = table("users").as("u");
    private static final Table<Record> USER_ROLES = table("user_roles").as("ur");
    private static final Table<Record> ROLES = table("roles").as("r");
    private static final Table<Record> ROLE_PERMISSIONS = table("role_permissions").as("rp");
    private static final Table<Record> PERMISSIONS = table("permissions").as("p");

    private static final Field<UUID> U_ID = field("u.id", UUID.class);
    private static final Field<String> U_USERNAME = field("u.username", String.class);
    private static final Field<String> U_EMAIL = field("u.email", String.class);
    private static final Field<Boolean> U_ENABLED = field("u.enabled", Boolean.class);
    private static final Field<Boolean> U_DELETED = field("u.deleted", Boolean.class);

    private static final Field<UUID> UR_USER_ID = field("ur.user_id", UUID.class);
    private static final Field<UUID> UR_ROLE_ID = field("ur.role_id", UUID.class);

    private static final Field<UUID> R_ID = field("r.id", UUID.class);
    private static final Field<String> R_NAME = field("r.name", String.class);
    private static final Field<String> R_DESCRIPTION = field("r.description", String.class);

    private static final Field<UUID> RP_ROLE_ID = field("rp.role_id", UUID.class);
    private static final Field<UUID> RP_PERMISSION_ID = field("rp.permission_id", UUID.class);

    private static final Field<UUID> P_ID = field("p.id", UUID.class);
    private static final Field<String> P_NAME = field("p.name", String.class);

    private final DSLContext dsl;

    /**
     * Immutable projection of tenant user count metrics computed in one SQL pass.
     */
    public record UserCountMetrics(long total, long active, long disabled, long softDeleted) {
    }

    /**
     * Computes total, active, disabled, and soft-deleted user counts in a single filtered aggregation.
     */
    public UserCountMetrics fetchUserCountMetrics() {
        final Field<Integer> totalUsersField = count().as("total_users");
        final Field<Integer> activeUsersField = count()
                .filterWhere(U_DELETED.isFalse().and(U_ENABLED.isTrue()))
                .as("active_users");
        final Field<Integer> disabledUsersField = count()
                .filterWhere(U_DELETED.isFalse().and(U_ENABLED.isFalse()))
                .as("disabled_users");
        final Field<Integer> deletedUsersField = count()
                .filterWhere(U_DELETED.isTrue())
                .as("deleted_users");

        final Record summary = dsl
                .select(totalUsersField, activeUsersField, disabledUsersField, deletedUsersField)
                .from(USERS)
                .fetchOne();

        if (summary == null) {
            return new UserCountMetrics(0L, 0L, 0L, 0L);
        }
        return new UserCountMetrics(
                summary.get(totalUsersField, Long.class),
                summary.get(activeUsersField, Long.class),
                summary.get(disabledUsersField, Long.class),
                summary.get(deletedUsersField, Long.class)
        );
    }

    /**
     * Aggregates per-role active user counts and assigned permission counts in one SQL query.
     */
    public List<RoleBreakdownRow> fetchRoleBreakdown() {
        final Field<Integer> userCountField = countDistinct(U_ID).as("assigned_user_count");
        final Field<Integer> permissionCountField = countDistinct(RP_PERMISSION_ID).as("assigned_permission_count");

        return dsl
                .select(R_NAME, R_DESCRIPTION, userCountField, permissionCountField)
                .from(ROLES)
                .leftJoin(USER_ROLES).on(UR_ROLE_ID.eq(R_ID))
                .leftJoin(USERS).on(U_ID.eq(UR_USER_ID).and(U_DELETED.isFalse()))
                .leftJoin(ROLE_PERMISSIONS).on(RP_ROLE_ID.eq(R_ID))
                .groupBy(R_ID, R_NAME, R_DESCRIPTION)
                .orderBy(R_NAME.asc())
                .fetch(record -> RoleBreakdownRow.builder()
                        .roleName(record.get(R_NAME))
                        .description(record.get(R_DESCRIPTION))
                        .assignedUserCount(record.get(userCountField, Long.class))
                        .assignedPermissionCount(record.get(permissionCountField, Long.class))
                        .build());
    }

    /**
     * Computes each user's assigned roles and effective deduplicated permissions in a single
     * multi-join SQL aggregation using PostgreSQL {@code array_agg(DISTINCT ...)}.
     *
     * @param includeDeleted whether soft-deleted users are included
     * @return ordered list of {@link UserAccessRow} projections
     */
    public List<UserAccessRow> fetchUsersAccessMatrix(final boolean includeDeleted) {
        final Field<String[]> rolesAgg = DSL.field(
                "COALESCE(array_agg(DISTINCT {0}) FILTER (WHERE {0} IS NOT NULL), ARRAY[]::varchar[])",
                String[].class,
                R_NAME
        ).as("roles");

        final Field<String[]> permissionsAgg = DSL.field(
                "COALESCE(array_agg(DISTINCT {0}) FILTER (WHERE {0} IS NOT NULL), ARRAY[]::varchar[])",
                String[].class,
                P_NAME
        ).as("effective_permissions");

        var query = dsl
                .select(U_ID, U_USERNAME, U_EMAIL, U_ENABLED, U_DELETED, rolesAgg, permissionsAgg)
                .from(USERS)
                .leftJoin(USER_ROLES).on(UR_USER_ID.eq(U_ID))
                .leftJoin(ROLES).on(R_ID.eq(UR_ROLE_ID))
                .leftJoin(ROLE_PERMISSIONS).on(RP_ROLE_ID.eq(R_ID))
                .leftJoin(PERMISSIONS).on(P_ID.eq(RP_PERMISSION_ID));

        if (!includeDeleted) {
            query.where(U_DELETED.isFalse());
        }

        return query
                .groupBy(U_ID, U_USERNAME, U_EMAIL, U_ENABLED, U_DELETED)
                .orderBy(U_USERNAME.asc())
                .fetch(record -> UserAccessRow.builder()
                        .userId(record.get(U_ID))
                        .username(record.get(U_USERNAME))
                        .email(record.get(U_EMAIL))
                        .enabled(Boolean.TRUE.equals(record.get(U_ENABLED)))
                        .deleted(Boolean.TRUE.equals(record.get(U_DELETED)))
                        .roles(toOrderedSet(record.get(rolesAgg)))
                        .effectivePermissions(toOrderedSet(record.get(permissionsAgg)))
                        .build());
    }

    private Set<String> toOrderedSet(final String[] values) {
        if (values == null || values.length == 0) {
            return Set.of();
        }
        final List<String> sorted = Arrays.stream(values)
                .sorted()
                .toList();
        return new LinkedHashSet<>(sorted);
    }
}
