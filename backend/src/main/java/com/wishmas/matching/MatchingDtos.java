package com.wishmas.matching;

import com.wishmas.events.EventStatus;
import com.wishmas.wishlists.RecipientWishlistService.RecipientWishlist;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class MatchingDtos {

    private MatchingDtos() {}

    static final String TEXT = "^[^\\p{Cc}<>]*$";

    public record ConfigurationRequest(@NotNull Boolean preventReciprocalPairs, @NotNull Boolean useHistoricalExclusions) {}

    public record ExclusionRequest(
            @NotNull UUID giverUserId,
            @NotNull UUID receiverUserId,
            Boolean mutual,
            @Size(max = 200) @Pattern(regexp = TEXT, message = "contains invalid characters") String reason) {}

    /** {@code confirm} must be true. A rematch needs {@code rematch=true} and a reason. */
    public record ExecuteRequest(
            boolean confirm,
            boolean rematch,
            @Size(max = 300) @Pattern(regexp = TEXT, message = "contains invalid characters") String reason) {}

    public record ExclusionView(UUID id, UUID giverUserId, String giverName, UUID receiverUserId, String receiverName, boolean mutual, String reason, Instant createdAt) {}

    public record Configuration(boolean preventReciprocalPairs, boolean useHistoricalExclusions, List<ExclusionView> exclusions, boolean editable) {}

    public record Issue(String code, String message, boolean blocking) {}

    /** Organizers only. Never contains assignments. */
    public record Readiness(boolean ready, int eligibleParticipants, int minimumParticipants, int pendingApprovals, int exclusions, List<Issue> issues, Boolean feasible) {}

    public record AuditEntry(String action, String actor, String details, Integer runNumber, Instant at) {}

    public record Status(
            EventStatus eventStatus,
            boolean matched,
            Instant matchedAt,
            Integer participantCount,
            Integer runNumber,
            boolean canExecute,
            boolean canRematch,
            Readiness readiness,
            List<AuditEntry> audit) {}

    /** The caller's own assignment. The only response that ever names a recipient. */
    public record MyAssignment(boolean matched, boolean participating, String recipientName, RecipientWishlist recipientWishlist, Instant assignedAt, boolean reassigned) {}
}
