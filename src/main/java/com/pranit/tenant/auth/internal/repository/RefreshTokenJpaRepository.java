package com.pranit.tenant.auth.internal.repository;

import com.pranit.tenant.auth.internal.domain.entity.RefreshToken;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Hibernate ORM repository for schema-scoped {@link RefreshToken} rotation and revocation.
 */
public interface RefreshTokenJpaRepository extends JpaRepository<RefreshToken, UUID> {

    /**
     * Acquires a row-level pessimistic write lock on the refresh token to prevent race conditions
     * during concurrent refresh rotation requests.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT rt FROM RefreshToken rt WHERE rt.jti = :jti")
    Optional<RefreshToken> findByJtiForUpdate(@Param("jti") String jti);

    /**
     * Revokes all active refresh tokens for a user (used on logout and reuse detection).
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE RefreshToken rt
            SET rt.revoked = TRUE,
                rt.version = rt.version + 1,
                rt.updatedAt = CURRENT_TIMESTAMP
            WHERE rt.userId = :userId
              AND rt.revoked = FALSE
            """)
    int revokeAllForUser(@Param("userId") UUID userId);

    /**
     * Deletes expired refresh tokens and stale revoked tokens older than {@code cutoff}.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            DELETE FROM RefreshToken rt
            WHERE rt.expiresAt < :cutoff
               OR (rt.revoked = TRUE AND rt.updatedAt < :cutoff)
            """)
    int deleteExpiredOrStaleRevoked(@Param("cutoff") Instant cutoff);
}
