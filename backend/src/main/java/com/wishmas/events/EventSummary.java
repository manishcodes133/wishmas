package com.wishmas.events;

import java.time.Instant;
import java.util.UUID;

/** An event in a list. */
public record EventSummary(
        UUID id,
        String name,
        String slug,
        EventType eventType,
        EventStatus status,
        String coverImageUrl,
        String timeZone,
        Instant registrationOpensAt,
        Instant registrationClosesAt,
        Instant giftExchangeAt,
        Integer participantCount,
        Integer participantLimit,
        Instant createdAt) {}
