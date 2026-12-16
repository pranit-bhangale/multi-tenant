package com.pranit.tenant.identity.internal.repository.jpa;

import com.pranit.tenant.identity.internal.domain.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Hibernate ORM repository for tenant-scoped {@link User} CRUD operations.
 *
 * <p>Avoids N+1 queries and Hibernate in-memory pagination warnings ({@code HHH90003004}) by:
 * <ul>
 *   <li>Fetching single users with multi-level {@link EntityGraph} ({@code roles}, {@code roles.permissions}).</li>
 *   <li>Paginating IDs first via {@link #findUserIds(boolean, Pageable)} and hydrating the full
 *       graph in one query via {@link #findDistinctWithRolesAndPermissionsByIdIn(Collection)}.</li>
 * </ul>
 */
public interface UserJpaRepository extends JpaRepository<User, UUID> {

    boolean existsByUsernameIgnoreCase(String username);

    boolean existsByEmailIgnoreCase(String email);

    @EntityGraph(attributePaths = {"roles", "roles.permissions"})
    Optional<User> findWithRolesAndPermissionsByIdAndDeletedFalse(UUID id);

    @EntityGraph(attributePaths = {"roles", "roles.permissions"})
    Optional<User> findWithRolesAndPermissionsByUsernameIgnoreCaseAndDeletedFalse(String username);

    @EntityGraph(attributePaths = {"roles", "roles.permissions"})
    Optional<User> findWithRolesAndPermissionsById(UUID id);

    @Query("""
            SELECT u.id
            FROM User u
            WHERE (:includeDeleted = TRUE OR u.deleted = FALSE)
            """)
    Page<UUID> findUserIds(@Param("includeDeleted") boolean includeDeleted, Pageable pageable);

    @Query("""
            SELECT u.id
            FROM User u
            WHERE (:includeDeleted = TRUE OR u.deleted = FALSE)
              AND (LOWER(u.username) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(u.email) LIKE LOWER(CONCAT('%', :keyword, '%')))
            """)
    Page<UUID> findUserIdsByKeyword(
            @Param("includeDeleted") boolean includeDeleted,
            @Param("keyword") String keyword,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {"roles", "roles.permissions"})
    List<User> findDistinctWithRolesAndPermissionsByIdIn(Collection<UUID> ids);
}
