package com.wishmas.moderation;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Moderation shapes. Queue items never carry reported content, chat participants other than the
 * reporter, or the author of anonymous content.
 */
public final class ModerationDtos {

    private ModerationDtos() {}

    public enum Source {
        CHAT_MESSAGE,
        WALL_POST,
        WALL_COMMENT,
        USER
    }

    public enum Status {
        OPEN,
        IN_REVIEW,
        RESOLVED,
        DISMISSED
    }

    public enum Resolution {
        NO_ACTION,
        CONTENT_HIDDEN,
        USER_WARNED,
        USER_SUSPENDED
    }

    public enum UserReportReason {
        HARASSMENT,
        INAPPROPRIATE,
        SPAM,
        IMPERSONATION,
        OTHER
    }

    public record Person(UUID userId, String name, String status) {}

    public record Ref(UUID id, String name) {}

    public record QueueItem(
            Source source,
            UUID reportId,
            String reason,
            String details,
            Instant createdAt,
            Status status,
            Resolution resolution,
            Person assignedTo,
            Person reporter,
            /** The reported user (user reports) or the named author of wall content; null for chat and anonymous content. */
            Person subject,
            Ref organization,
            Ref event,
            /** The organizers' own handling of wall reports (OPEN / RESOLVED / DISMISSED). */
            String organizerStatus,
            int notes,
            boolean contentAvailable,
            boolean canHide,
            boolean authorHidden) {}

    public record Note(UUID id, Person author, String body, Instant createdAt) {}

    public record HistoryEntry(String action, Person actor, Instant occurredAt, Map<String, Object> details) {}

    public record CaseView(QueueItem item, List<Note> notes, List<HistoryEntry> history, boolean viewerIsAdmin) {}

    /** The reported item's text, returned only after a recorded justification. */
    public record ReportedContent(String title, String body, Instant createdAt, boolean hidden) {}

    public record StatusRequest(@NotNull Status status, Resolution resolution, @Size(max = 2000) String note) {}

    public record NoteRequest(@NotBlank @Size(max = 2000) String body) {}

    public record JustificationRequest(@NotBlank @Size(min = 20, max = 500) String justification) {}

    public record SuspendRequest(@NotBlank @Size(min = 5, max = 500) String reason) {}

    public record UserReportRequest(@NotNull UUID organizationId, @NotNull UserReportReason reason, @Size(max = 500) String details) {}
}
