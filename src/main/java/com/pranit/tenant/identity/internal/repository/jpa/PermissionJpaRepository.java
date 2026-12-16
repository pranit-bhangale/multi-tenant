package com.pranit.tenant.identity.internal.repository.jpa;

import com.pranit.tenant.identity.api.PermissionName;
import com.pranit.tenant.identity.internal.domain.entity.Permission;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Hibernate ORM repository for tenant-scoped {@link Permission} CRUD operations.
 */
public interface PermissionJpaRepository extends JpaRepository<Permission, UUID> {

    Optional<Permission> findByName(PermissionName name);

    Set<Permission> findByNameIn(Collection<PermissionName> names);

    List<Permission> findAllByOrderByNameAsc();
}
