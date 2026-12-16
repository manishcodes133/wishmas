package com.wishmas.wishlists;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EventWishlistRepository extends JpaRepository<EventWishlist, UUID> {

    Optional<EventWishlist> findByEventIdAndUserId(UUID eventId, UUID userId);

    List<EventWishlist> findByEventId(UUID eventId);
}
