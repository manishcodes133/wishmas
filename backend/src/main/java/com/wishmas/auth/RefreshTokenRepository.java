package com.wishmas.auth;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {

    Optional<RefreshToken> findByTokenHash(String tokenHash);

    /** Wins (returns 1) for exactly one of any number of concurrent rotations of the same token. */
    @Modifying(flushAutomatically = true)
    @Query("update RefreshToken r set r.rotatedAt = :now where r.id = :id and r.rotatedAt is null and r.revokedAt is null")
    int markRotated(@Param("id") UUID id, @Param("now") Instant now);

    @Modifying(flushAutomatically = true)
    @Query("update RefreshToken r set r.revokedAt = :now where r.familyId = :familyId and r.revokedAt is null")
    int revokeFamily(@Param("familyId") UUID familyId, @Param("now") Instant now);

    @Modifying(flushAutomatically = true)
    @Query("update RefreshToken r set r.revokedAt = :now where r.userId = :userId and r.revokedAt is null")
    int revokeAllForUser(@Param("userId") UUID userId, @Param("now") Instant now);

    @Modifying(flushAutomatically = true)
    @Query("update RefreshToken r set r.revokedAt = :now where r.userId = :userId and r.familyId <> :keepFamily and r.revokedAt is null")
    int revokeAllForUserExceptFamily(
            @Param("userId") UUID userId, @Param("keepFamily") UUID keepFamily, @Param("now") Instant now);

    @Modifying
    @Query("delete from RefreshToken r where r.familyExpiresAt < :cutoff or r.expiresAt < :cutoff")
    int deleteExpiredBefore(@Param("cutoff") Instant cutoff);
}
