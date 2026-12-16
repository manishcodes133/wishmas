package com.wishmas.christmaswall;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Christmas Wall API shapes. Anonymous content has {@code author = null}: the author's id, name and
 * picture are never part of a response, for organizers neither. {@code mine} is only ever true for
 * the caller's own content.
 */
public final class WallDtos {

    private WallDtos() {}

    static final String TEXT = "^[^\\p{Cc}<>]*$";
    static final String MULTILINE = "^(?:[^\\p{Cc}]|[\\n\\r\\t])*$";

    public enum PostType { TEXT, IMAGE, ANNOUNCEMENT }

    public enum Filter { ALL, ANNOUNCEMENTS, ARCHIVED }

    public enum ReportReason { HARASSMENT, INAPPROPRIATE, SPAM, IDENTITY, OTHER }

    public enum ModerationAction { HIDE, RESTORE, DISMISS, DELETE }

    public record Author(UUID userId, String displayName, boolean hasAvatar) {}

    public record Image(int width, int height) {}

    public record Post(
            UUID id,
            PostType type,
            String title,
            String body,
            boolean anonymous,
            @Schema(description = "Null for anonymous posts") Author author,
            Image image,
            boolean pinned,
            boolean archived,
            int likeCount,
            boolean likedByMe,
            int commentCount,
            Instant createdAt,
            Instant editedAt,
            boolean mine,
            boolean canEdit,
            boolean canDelete,
            boolean canManage) {}

    public record Comment(UUID id, UUID postId, String body, boolean anonymous, Author author, Instant createdAt, boolean mine, boolean canDelete) {}

    public record CursorPage<T>(List<T> items, @Schema(description = "Pass as `cursor` for the next page; null at the end") String nextCursor) {}

    public record WallInfo(
            boolean enabled,
            boolean canPost,
            boolean canPostAnonymously,
            boolean canAnnounce,
            boolean canModerate,
            @Schema(description = "Why posting is not possible, or null") String readOnlyReason,
            @Schema(description = "Items waiting for review (organizers only, otherwise 0)") int openReports,
            List<Post> pinned,
            @Schema(description = "Newest active announcement, for the banner") Post latestAnnouncement) {}

    public record CreatePost(
            @Size(max = 120) @Pattern(regexp = TEXT, message = "contains invalid characters") String title,
            @Size(max = 2000) @Pattern(regexp = MULTILINE, message = "contains invalid characters") String body,
            @Schema(description = "Post without your name (only where the event allows it)") Boolean anonymous,
            @Schema(description = "Organizers: publish as an announcement (needs a title)") Boolean announcement) {}

    public record UpdatePost(
            @Size(max = 120) @Pattern(regexp = TEXT, message = "contains invalid characters") String title,
            @Size(max = 2000) @Pattern(regexp = MULTILINE, message = "contains invalid characters") String body) {}

    public record CreateComment(
            @NotBlank @Size(max = 1000) @Pattern(regexp = MULTILINE, message = "contains invalid characters") String body,
            Boolean anonymous) {}

    public record Like(boolean liked, int likeCount) {}

    public record ReportRequest(@NotNull ReportReason reason, @Size(max = 500) @Pattern(regexp = MULTILINE, message = "contains invalid characters") String details) {}

    public record ModerationRequest(@NotNull ModerationAction action) {}

    public record ReasonCount(ReportReason reason, int count) {}

    public record ModerationItem(
            String kind,
            UUID id,
            UUID postId,
            PostType postType,
            String title,
            String body,
            boolean hasImage,
            boolean hidden,
            boolean anonymous,
            @Schema(description = "Null for anonymous content") String authorName,
            int openReports,
            List<ReasonCount> reasons,
            List<String> details,
            Instant createdAt,
            Instant lastReportedAt) {}
}
