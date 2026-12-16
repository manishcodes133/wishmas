package com.wishmas.gifts;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface GiftRepository extends JpaRepository<Gift, UUID> {

    Optional<Gift> findByAssignmentId(UUID assignmentId);
}
