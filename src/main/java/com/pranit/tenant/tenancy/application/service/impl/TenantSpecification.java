package com.pranit.tenant.tenancy.application.service.impl;

import com.pranit.tenant.tenancy.internal.domain.entity.Tenant;
import com.pranit.tenant.tenancy.internal.domain.entity.TenantStatus;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Reusable JPA {@link Specification} predicates for filtering non-deleted {@link Tenant} records.
 */
public final class TenantSpecification {

    private TenantSpecification() {
    }

    public static Specification<Tenant> searchKeyword(final String keyword) {
        return search(keyword, null);
    }

    /**
     * Filters non-deleted tenants optionally matching status and company name, code, or email.
     */
    public static Specification<Tenant> search(final String keyword, final TenantStatus status) {
        return (root, _, cb) -> {
            final List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.isFalse(root.get("deleted")));
            if (status != null) predicates.add(cb.equal(root.get("status"), status));
            if (keyword != null && !keyword.isBlank()) {
                final String pattern = "%" + keyword.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("companyName")), pattern),
                        cb.like(cb.lower(root.get("companyCode")), pattern),
                        cb.like(cb.lower(root.get("email")), pattern)
                ));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }
}
