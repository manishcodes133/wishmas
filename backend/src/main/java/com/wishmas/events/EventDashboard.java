package com.wishmas.events;

import com.wishmas.common.api.ApiError.FieldViolation;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;

/** Everything the event overview needs in one call. Contains no participant identities. */
@Schema(name = "EventDashboard")
public record EventDashboard(
        EventResponse event,
        @Schema(description = "Index of the current status on the normal path (DRAFT=0 ... COMPLETED=7); -1 when cancelled") int progressStep,
        int progressSteps,
        RegistrationPhase registrationPhase,
        List<Milestone> milestones,
        @Schema(description = "Things that need attention soon, e.g. REGISTRATION_CLOSES_SOON") List<String> attention,
        @Schema(description = "Organizers only, drafts only: what must be fixed before publishing") List<FieldViolation> publishIssues,
        @Schema(description = "Organizers only: recent lifecycle changes") List<StatusChangeView> history) {

    public enum RegistrationPhase {
        NOT_SCHEDULED,
        NOT_YET_OPEN,
        OPEN,
        CLOSED
    }

    public record Milestone(String key, String label, Instant at, boolean passed) {}

    public record StatusChangeView(EventStatus from, EventStatus to, String actor, String reason, boolean overrideUsed, Instant at) {}
}
