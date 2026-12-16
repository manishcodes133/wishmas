package com.wishmas.users;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<User, UUID> {

    /** {@code email} must already be normalized (see {@link EmailAddresses#normalize}). */
    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    @Query("select (count(u) > 0) from User u where u.id = :id and u.emailVerifiedAt is not null and u.status = 'ACTIVE'")
    boolean isVerifiedAndActive(@Param("id") UUID id);

    @Query("select (count(u) > 0) from User u where u.id = :id and u.status = 'ACTIVE'")
    boolean isActiveById(@Param("id") UUID id);
}
