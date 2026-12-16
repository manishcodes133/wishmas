package com.wishmas.events;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EventStatusChangeRepository extends JpaRepository<EventStatusChange, UUID> {

    List<EventStatusChange> findTop20ByEventIdOrderByOccurredAtDesc(UUID eventId);
}
