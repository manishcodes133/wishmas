package com.wishmas.users;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserProfileRepository extends JpaRepository<UserProfile, UUID> {

    boolean existsByUsernameAndUserIdNot(String username, UUID userId);
}
