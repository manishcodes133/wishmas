package com.wishmas.auth;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AuthTokenRepository extends JpaRepository<AuthToken, UUID> {

    Optional<AuthToken> findByTokenHashAndType(String tokenHash, AuthTokenType type);

    /**
     * Atomically marks a token consumed. Returns 1 only for the single caller that wins, so two
     * concurrent requests can never both use the same token.
     */
    @Modifying(flushAutomatically = true)
    @Query("update AuthToken t set t.consumedAt = :now where t.id = :id and t.consumedAt is null")
    int consume(@Param("id") UUID id, @Param("now") Instant now);

    /** Invalidates every outstanding token of a type for a user (a newer one replaces them). */
    @Modifying(flushAutomatically = true)
    @Query("update AuthToken t set t.consumedAt = :now where t.userId = :userId and t.type = :type and t.consumedAt is null")
    int consumeAll(@Param("userId") UUID userId, @Param("type") AuthTokenType type, @Param("now") Instant now);

    @Modifying
    @Query("delete from AuthToken t where t.expiresAt < :cutoff")
    int deleteExpiredBefore(@Param("cutoff") Instant cutoff);
}
