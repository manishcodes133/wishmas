package com.wishmas.events;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.UUID;

/** An event as one caller sees it. Instants are UTC; {@code localTimes} are the same moments in the event's time zone. */
@Schema(name = "Event")
public record EventResponse(
        UUID id,
        UUID organizationId,
        String organizationName,
        String name,
        String slug,
        String description,
        EventType eventType,
        String coverImageUrl,
        String customMessage,
        String timeZone,
        EventStatus status,
        Budget budget,
        Registration registration,
        Schedule schedule,
        LocalSchedule localTimes,
        Participation participation,
        @Schema(description = "Null until participant registration exists (a later phase); never a made-up number") Integer participantCount,
        String createdBy,
        Instant publishedAt,
        Instant cancelledAt,
        String cancellationReason,
        Instant createdAt,
        Instant updatedAt,
        EventPermissions permissions) {

    public record Budget(boolean hasBudgetLimit, BigDecimal minimumBudget, BigDecimal maximumBudget, String currency) {}

    public record Registration(
            Instant opensAt,
            Instant closesAt,
            Integer participantLimit,
            int minimumParticipants,
            boolean allowSelfRegistration,
            boolean requireOrganizerApproval,
            boolean allowLateRegistration,
            boolean allowMemberWithdrawal) {}

    public record Schedule(Instant matchingScheduledAt, Instant giftPurchaseDeadline, Instant giftExchangeAt, Instant revealScheduledAt) {}

    /** The editable local values, exactly as an organizer would type them in the event's time zone. */
    public record LocalSchedule(
            LocalDateTime registrationOpensAt,
            LocalDateTime registrationClosesAt,
            LocalDateTime matchingScheduledAt,
            LocalDateTime giftPurchaseDeadline,
            LocalDateTime giftExchangeAt,
            LocalDateTime revealScheduledAt) {}

    public record Participation(
            boolean requireWishlist,
            boolean allowAnonymousChat,
            boolean allowWishlistUpdatesAfterMatching,
            boolean wallEnabled,
            boolean allowAnonymousWallPosts) {}
}
