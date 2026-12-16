package com.wishmas.participants;

import com.wishmas.events.EventStatus;
import com.wishmas.events.EventType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

/** Request and response shapes of the participant API. Only names are exposed, never e-mail addresses. */
public final class ParticipantDtos {

    private ParticipantDtos() {}

    static final String MULTILINE = "^[^<>\\p{Cc}]*(?:[\\r\\n]+[^<>\\p{Cc}]*)*$";

    public record JoinRequest(
            @Size(max = 200) @Pattern(regexp = "^[A-Za-z0-9_-]*$", message = "is not a valid link") String linkToken) {}

    public record DecisionRequest(
            @Size(max = 500) @Pattern(regexp = MULTILINE, message = "contains invalid characters") String reason) {}

    public record AddParticipantRequest(@NotNull UUID userId) {}

    public record ParticipantView(
            UUID id,
            UUID userId,
            String name,
            ParticipantStatus status,
            ParticipantSource source,
            Instant registeredAt,
            Instant approvedAt,
            Instant rejectedAt,
            Instant withdrawnAt,
            Instant removedAt,
            String decisionReason,
            boolean onboardingComplete) {}

    /** Whether the signed-in user can register now, and why not when they can't. */
    public record Eligibility(boolean canJoin, String reason, boolean requiresApproval, boolean linkRequired, boolean spotsAvailable) {}

    public record MyParticipation(ParticipantView participant, Eligibility eligibility, boolean canLeave, boolean canCompleteOnboarding) {}

    /** Counts. The status breakdown and onboarding count are for organizers only (null for others). */
    public record Summary(
            long approved,
            Long pending,
            Long rejected,
            Long withdrawn,
            Long removed,
            Long onboardingIncomplete,
            Integer participantLimit,
            int minimumParticipants,
            boolean minimumReached,
            Integer spotsLeft) {}

    public record JoinLinkStatus(boolean enabled, Instant createdAt) {}

    /** The raw token is returned only when the link is created; the server keeps only its hash. */
    public record JoinLinkCreated(String token, Instant createdAt) {}

    public record MyEvent(
            UUID eventId,
            String eventName,
            EventType eventType,
            EventStatus eventStatus,
            String coverImageUrl,
            String timeZone,
            UUID organizationId,
            String organizationName,
            Instant giftExchangeAt,
            ParticipantStatus participantStatus,
            boolean onboardingComplete,
            Instant registeredAt) {}
}
