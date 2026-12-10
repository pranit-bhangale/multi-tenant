package com.pranit.tenant.identity.internal.repository.jpa;

import com.pranit.tenant.identity.api.RoleName;
import com.pranit.tenant.identity.internal.domain.entity.Role;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Hibernate ORM repository for tenant-scoped {@link Role} CRUD operations.
 *
 * <p>Uses {@link EntityGraph} to eagerly join {@code permissions} in a single SQL query
 * and prevent N+1 lazy collection queries.</p>
 */
public interface RoleJpaRepository extends JpaRepository<Role, UUID> {

    @EntityGraph(attributePaths = "permissions")
    List<Role> findAllWithPermissionsByOrderByNameAsc();

    @EntityGraph(attributePaths = "permissions")
    Optional<Role> findWithPermissionsByName(RoleName name);

    @EntityGraph(attributePaths = "permissions")
    Set<Role> findWithPermissionsByNameIn(Collection<RoleName> names);
}
