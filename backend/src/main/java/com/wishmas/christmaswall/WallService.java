package com.wishmas.christmaswall;

import com.wishmas.christmaswall.WallDtos.Author;
import com.wishmas.christmaswall.WallDtos.Comment;
import com.wishmas.christmaswall.WallDtos.CreateComment;
import com.wishmas.christmaswall.WallDtos.CreatePost;
import com.wishmas.christmaswall.WallDtos.CursorPage;
import com.wishmas.christmaswall.WallDtos.Filter;
import com.wishmas.christmaswall.WallDtos.Image;
import com.wishmas.christmaswall.WallDtos.Like;
import com.wishmas.christmaswall.WallDtos.ModerationAction;
import com.wishmas.christmaswall.WallDtos.ModerationItem;
import com.wishmas.christmaswall.WallDtos.Post;
import com.wishmas.christmaswall.WallDtos.PostType;
import com.wishmas.christmaswall.WallDtos.ReasonCount;
import com.wishmas.christmaswall.WallDtos.ReportReason;
import com.wishmas.christmaswall.WallDtos.ReportRequest;
import com.wishmas.christmaswall.WallDtos.UpdatePost;
import com.wishmas.christmaswall.WallDtos.WallInfo;
import com.wishmas.christmaswall.WallStore.CommentRow;
import com.wishmas.christmaswall.WallStore.Cursor;
import com.wishmas.christmaswall.WallStore.ModerationRow;
import com.wishmas.christmaswall.WallStore.NewPost;
import com.wishmas.christmaswall.WallStore.PostRow;
import com.wishmas.common.exception.ApiException;
import com.wishmas.common.exception.BusinessRuleException;
import com.wishmas.common.exception.ErrorCode;
import com.wishmas.common.exception.FieldValidationException;
import com.wishmas.common.exception.ResourceNotFoundException;
import com.wishmas.common.ratelimit.RateLimiter;
import com.wishmas.common.storage.ObjectStorage;
import com.wishmas.events.Event;
import com.wishmas.events.EventAccess;
import com.wishmas.events.EventRepository;
import com.wishmas.events.EventStatus;
import com.wishmas.notifications.Notifier;
import com.wishmas.participants.EventParticipantRepository;
import com.wishmas.participants.ParticipantStatus;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Christmas Wall rules.
 *
 * <ul>
 *   <li>The wall belongs to one event and is open to its approved participants and its organizers
 *       (organization owner/admins). Everyone else gets 403/404 like the rest of the event API.
 *   <li>Anonymous posts and comments are allowed only when the event allows them. Their author is
 *       never returned: not to other participants, not to organizers, not in moderation views.
 *   <li>Announcements are organizer-only, always named, and are the only posts that can be pinned
 *       or archived. Creating one notifies the event's participants.
 *   <li>Content is plain text (no HTML is ever rendered). Images are re-encoded by
 *       {@link WallImageProcessor} and served only through {@link #image}.
 *   <li>Reports from {@code autoHideReports} different people hide an item until an organizer
 *       reviews it.
 * </ul>
 */
@Service
public class WallService {

    static final int MAX_PINNED = 3;

    private final EventRepository events;
    private final EventAccess access;
    private final EventParticipantRepository participants;
    private final WallStore store;
    private final WallImageProcessor images;
    private final ObjectStorage storage;
    private final Notifier notifier;
    private final RateLimiter limiter;
    private final int postsPerHour;
    private final int commentsPerHour;
    private final int reportsPerHour;
    private final int autoHideReports;

    WallService(
            EventRepository events,
            EventAccess access,
            EventParticipantRepository participants,
            WallStore store,
            WallImageProcessor images,
            ObjectStorage storage,
            Notifier notifier,
            RateLimiter limiter,
            @Value("${wishmas.wall.posts-per-hour:10}") int postsPerHour,
            @Value("${wishmas.wall.comments-per-hour:60}") int commentsPerHour,
            @Value("${wishmas.wall.reports-per-hour:10}") int reportsPerHour,
            @Value("${wishmas.wall.auto-hide-reports:3}") int autoHideReports) {
        this.events = events;
        this.access = access;
        this.participants = participants;
        this.store = store;
        this.images = images;
        this.storage = storage;
        this.notifier = notifier;
        this.limiter = limiter;
        this.postsPerHour = postsPerHour;
        this.commentsPerHour = commentsPerHour;
        this.reportsPerHour = reportsPerHour;
        this.autoHideReports = Math.max(1, autoHideReports);
    }

    /** The caller's standing on one event's wall. */
    private record Wall(Event event, UUID userId, boolean organizer, boolean manage, String readOnlyReason) {

        boolean writable() {
            return readOnlyReason == null;
        }

        UUID eventId() {
            return event.getId();
        }
    }

    // ------------------------------------------------------------------ wall & feed

    @Transactional(readOnly = true)
    public WallInfo info(UUID eventId, UUID userId) {
        Wall w = wall(eventId, userId, false);
        if (!w.event().isWallEnabled()) {
            return new WallInfo(false, false, false, false, w.manage(), "The Christmas Wall is turned off for this event", 0, List.of(), null);
        }
        List<Post> pinned = store.pinned(eventId, userId).stream().map(r -> view(r, w)).toList();
        Post latest = store.latestAnnouncement(eventId, userId).map(r -> view(r, w)).orElse(null);
        return new WallInfo(
                true,
                w.writable(),
                w.writable() && w.event().isAllowAnonymousWallPosts(),
                w.writable() && w.manage(),
                w.manage(),
                w.readOnlyReason(),
                w.organizer() ? store.openReportsForEvent(eventId) : 0,
                pinned,
                latest);
    }

    @Transactional(readOnly = true)
    public CursorPage<Post> feed(UUID eventId, UUID userId, Filter filter, String cursor, int size) {
        Wall w = wall(eventId, userId, true);
        Filter f = filter == null ? Filter.ALL : filter;
        if (f == Filter.ARCHIVED && !w.organizer()) {
            throw new ApiException(ErrorCode.ACCESS_DENIED, "Only organizers can see archived announcements");
        }
        int limit = clamp(size, 20);
        List<PostRow> rows = store.feed(eventId, userId, f, decode(cursor), limit + 1);
        boolean more = rows.size() > limit;
        List<PostRow> page = more ? rows.subList(0, limit) : rows;
        String next = more ? encode(page.getLast().createdAt(), page.getLast().id()) : null;
        return new CursorPage<>(page.stream().map(r -> view(r, w)).toList(), next);
    }

    // ------------------------------------------------------------------ posts

    @Transactional
    public Post create(UUID eventId, UUID userId, CreatePost request, byte[] imageUpload) {
        Wall w = writable(wall(eventId, userId, true));
        boolean announcement = Boolean.TRUE.equals(request.announcement());
        boolean anonymous = Boolean.TRUE.equals(request.anonymous());
        if (announcement && !w.manage()) {
            throw new ApiException(ErrorCode.ACCESS_DENIED, "Only organizers can publish announcements");
        }
        if (anonymous && announcement) {
            throw new FieldValidationException("anonymous", "Announcements are always posted with your name");
        }
        if (anonymous && !w.event().isAllowAnonymousWallPosts()) {
            throw new BusinessRuleException("Anonymous posts are not allowed on this event's wall");
        }
        String title = title(request.title(), announcement);
        String body = trim(request.body());
        boolean hasImage = imageUpload != null && imageUpload.length > 0;
        if (body.isEmpty() && !hasImage && !announcement) {
            throw new FieldValidationException("body", "Write something or add a photo");
        }
        limiter.hit("wall:post", userId.toString(), postsPerHour, Duration.ofHours(1));

        PostType type = announcement ? PostType.ANNOUNCEMENT : hasImage ? PostType.IMAGE : PostType.TEXT;
        UUID id = UUID.randomUUID();
        String key = null;
        WallImageProcessor.Processed image = null;
        if (hasImage) {
            image = images.process(imageUpload);
            key = "wall/" + eventId + "/" + id;
            storage.put(key, image.data(), image.contentType());
            String stored = key;
            // The row and the file go together: a rolled-back post leaves no orphan file.
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    if (status != STATUS_COMMITTED) {
                        storage.delete(stored);
                    }
                }
            });
        }
        store.insertPost(new NewPost(id, eventId, userId, type, anonymous, title, body, key,
                image == null ? null : image.contentType(),
                image == null ? null : image.width(),
                image == null ? null : image.height(),
                image == null ? null : image.data().length));
        if (announcement) {
            notifier.announcement(eventId, id, userId, title, body.isEmpty() ? "New announcement on the Christmas Wall" : body);
        }
        return view(store.post(id, userId).orElseThrow(), w);
    }

    @Transactional
    public Post update(UUID eventId, UUID postId, UUID userId, UpdatePost request) {
        Wall w = writable(wall(eventId, userId, true));
        PostRow post = visiblePost(w, postId);
        boolean announcement = post.type() == PostType.ANNOUNCEMENT;
        if (announcement ? !w.manage() : !post.authorId().equals(userId)) {
            throw new ApiException(ErrorCode.ACCESS_DENIED, announcement ? "Only organizers can edit announcements" : "You can only edit your own posts");
        }
        String title = title(request.title(), announcement);
        String body = trim(request.body());
        if (body.isEmpty() && post.type() == PostType.TEXT) {
            throw new FieldValidationException("body", "Write something");
        }
        store.updatePost(postId, title, body);
        return view(store.post(postId, userId).orElseThrow(), w);
    }

    /** Authors can always remove their own posts; organizers can remove any post of the event. */
    @Transactional
    public void delete(UUID eventId, UUID postId, UUID userId) {
        Wall w = wall(eventId, userId, false);
        PostRow post = postOf(w, postId);
        if (!post.authorId().equals(userId) && !w.manage()) {
            throw new ApiException(ErrorCode.ACCESS_DENIED, "You can only delete your own posts");
        }
        store.deletePost(postId).ifPresent(this::deleteAfterCommit);
    }

    @Transactional
    public Like like(UUID eventId, UUID postId, UUID userId, boolean liked) {
        Wall w = writable(wall(eventId, userId, true));
        visiblePost(w, postId);
        limiter.hit("wall:like", userId.toString(), 120, Duration.ofMinutes(1));
        if (liked) {
            store.like(postId, userId);
        } else {
            store.unlike(postId, userId);
        }
        return new Like(liked, store.likeCount(postId));
    }

    @Transactional
    public Post pin(UUID eventId, UUID postId, UUID userId, boolean pinned) {
        Wall w = announcement(eventId, postId, userId);
        PostRow post = visiblePost(w, postId);
        if (pinned) {
            if (post.archivedAt() != null) {
                throw new BusinessRuleException("Restore the announcement before pinning it");
            }
            if (post.pinnedAt() == null && store.pinnedCount(eventId) >= MAX_PINNED) {
                throw new BusinessRuleException("At most " + MAX_PINNED + " announcements can be pinned; unpin one first");
            }
        }
        store.setPinned(postId, pinned);
        return view(store.post(postId, userId).orElseThrow(), w);
    }

    @Transactional
    public Post archive(UUID eventId, UUID postId, UUID userId, boolean archived) {
        Wall w = announcement(eventId, postId, userId);
        visiblePost(w, postId);
        store.setArchived(postId, archived);
        return view(store.post(postId, userId).orElseThrow(), w);
    }

    public record StoredImage(String contentType, byte[] data) {}

    @Transactional(readOnly = true)
    public StoredImage image(UUID eventId, UUID postId, UUID userId) {
        Wall w = wall(eventId, userId, true);
        PostRow post = postOf(w, postId);
        // Hidden content stays reviewable for organizers only.
        if ((post.hidden() && !w.organizer()) || post.imageKey() == null) {
            throw new ResourceNotFoundException("Image");
        }
        byte[] data = storage.get(post.imageKey()).orElseThrow(() -> new ResourceNotFoundException("Image"));
        return new StoredImage(post.imageContentType(), data);
    }

    // ------------------------------------------------------------------ comments

    @Transactional(readOnly = true)
    public CursorPage<Comment> comments(UUID eventId, UUID postId, UUID userId, String cursor, int size) {
        Wall w = wall(eventId, userId, true);
        visiblePost(w, postId);
        int limit = clamp(size, 20);
        List<CommentRow> rows = store.comments(postId, decode(cursor), limit + 1);
        boolean more = rows.size() > limit;
        List<CommentRow> page = more ? rows.subList(0, limit) : rows;
        String next = more ? encode(page.getLast().createdAt(), page.getLast().id()) : null;
        return new CursorPage<>(page.stream().map(r -> view(r, w)).toList(), next);
    }

    @Transactional
    public Comment comment(UUID eventId, UUID postId, UUID userId, CreateComment request) {
        Wall w = writable(wall(eventId, userId, true));
        PostRow post = visiblePost(w, postId);
        boolean anonymous = Boolean.TRUE.equals(request.anonymous());
        if (anonymous && !w.event().isAllowAnonymousWallPosts()) {
            throw new BusinessRuleException("Anonymous comments are not allowed on this event's wall");
        }
        String body = trim(request.body());
        if (body.isEmpty()) {
            throw new FieldValidationException("body", "Write a comment");
        }
        limiter.hit("wall:comment", userId.toString(), commentsPerHour, Duration.ofHours(1));
        UUID id = UUID.randomUUID();
        store.insertComment(id, postId, eventId, userId, anonymous, body);
        CommentRow row = store.comment(id).orElseThrow();
        if (!post.authorId().equals(userId)) {
            notifier.wallComment(eventId, postId, id, post.authorId(), anonymous ? "Someone" : row.authorName(), body);
        }
        return view(row, w);
    }

    @Transactional
    public void deleteComment(UUID eventId, UUID commentId, UUID userId) {
        Wall w = wall(eventId, userId, false);
        CommentRow comment = commentOf(w, commentId);
        if (!comment.authorId().equals(userId) && !w.manage()) {
            throw new ApiException(ErrorCode.ACCESS_DENIED, "You can only delete your own comments");
        }
        store.deleteComment(commentId);
    }

    // ------------------------------------------------------------------ reports & moderation

    @Transactional
    public void reportPost(UUID eventId, UUID postId, UUID userId, ReportRequest request) {
        Wall w = wall(eventId, userId, true);
        PostRow post = visiblePost(w, postId);
        if (post.authorId().equals(userId)) {
            throw new BusinessRuleException("You can't report your own post");
        }
        report(w, postId, null, request);
    }

    @Transactional
    public void reportComment(UUID eventId, UUID commentId, UUID userId, ReportRequest request) {
        Wall w = wall(eventId, userId, true);
        CommentRow comment = commentOf(w, commentId);
        if (comment.hidden()) {
            throw new ResourceNotFoundException("Comment");
        }
        if (comment.authorId().equals(userId)) {
            throw new BusinessRuleException("You can't report your own comment");
        }
        report(w, null, commentId, request);
    }

    private void report(Wall w, UUID postId, UUID commentId, ReportRequest request) {
        limiter.hit("wall:report", w.userId().toString(), reportsPerHour, Duration.ofHours(1));
        UUID reportId = UUID.randomUUID();
        String details = request.details() == null || request.details().isBlank() ? null : request.details().trim();
        if (!store.report(reportId, w.eventId(), postId, commentId, w.userId(), request.reason(), details)) {
            return; // already reported by this person: nothing new for moderators
        }
        String column = postId != null ? "post_id" : "comment_id";
        UUID target = postId != null ? postId : commentId;
        if (store.openReports(column, target) >= autoHideReports) {
            if (postId != null) {
                store.setPostHidden(postId, true, null);
            } else {
                store.setCommentHidden(commentId, true, null);
            }
        }
        notifier.wallReported(w.eventId(), reportId);
    }

    @Transactional(readOnly = true)
    public List<ModerationItem> moderationQueue(UUID eventId, UUID userId) {
        Wall w = wall(eventId, userId, false);
        if (!w.organizer()) {
            throw new ApiException(ErrorCode.ACCESS_DENIED, "Only organizers can review reported content");
        }
        Map<UUID, Map<ReportReason, Integer>> reasons = store.openReasons(eventId);
        Map<UUID, List<String>> details = store.openDetails(eventId);
        List<ModerationRow> rows = new ArrayList<>(store.moderationQueue(eventId));
        rows.sort(Comparator.comparing(ModerationRow::lastReportedAt, Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(ModerationRow::createdAt, Comparator.reverseOrder()));
        return rows.stream().map(r -> new ModerationItem(
                r.kind(),
                r.id(),
                r.postId(),
                r.postType(),
                r.title(),
                r.body(),
                r.hasImage(),
                r.hidden(),
                r.anonymous(),
                r.anonymous() ? null : r.authorName(),
                r.openReports(),
                reasons.getOrDefault(r.id(), Map.of()).entrySet().stream()
                        .map(e -> new ReasonCount(e.getKey(), e.getValue()))
                        .sorted(Comparator.comparingInt(ReasonCount::count).reversed())
                        .toList(),
                details.getOrDefault(r.id(), List.of()),
                r.createdAt(),
                r.lastReportedAt())).toList();
    }

    @Transactional
    public void moderatePost(UUID eventId, UUID postId, UUID userId, ModerationAction action) {
        Wall w = moderator(eventId, userId);
        postOf(w, postId);
        switch (action) {
            case HIDE -> {
                store.setPostHidden(postId, true, userId);
                store.closeReports("post_id", postId, "RESOLVED", userId);
            }
            case RESTORE -> {
                store.setPostHidden(postId, false, userId);
                store.closeReports("post_id", postId, "DISMISSED", userId);
            }
            case DISMISS -> store.closeReports("post_id", postId, "DISMISSED", userId);
            case DELETE -> store.deletePost(postId).ifPresent(this::deleteAfterCommit);
        }
    }

    @Transactional
    public void moderateComment(UUID eventId, UUID commentId, UUID userId, ModerationAction action) {
        Wall w = moderator(eventId, userId);
        commentOf(w, commentId);
        switch (action) {
            case HIDE -> {
                store.setCommentHidden(commentId, true, userId);
                store.closeReports("comment_id", commentId, "RESOLVED", userId);
            }
            case RESTORE -> {
                store.setCommentHidden(commentId, false, userId);
                store.closeReports("comment_id", commentId, "DISMISSED", userId);
            }
            case DISMISS -> store.closeReports("comment_id", commentId, "DISMISSED", userId);
            case DELETE -> store.deleteComment(commentId);
        }
    }

    // ------------------------------------------------------------------ access

    private Wall wall(UUID eventId, UUID userId, boolean requireEnabled) {
        Event event = events.findById(eventId).orElseThrow(EventAccess::notFound);
        EventAccess.Context context = access.view(event, userId);
        boolean organizer = context.isOrganizer();
        if (!organizer && !isApproved(eventId, userId)) {
            throw new ApiException(ErrorCode.ACCESS_DENIED, "The Christmas Wall is open to this event's confirmed participants");
        }
        if (requireEnabled && !event.isWallEnabled()) {
            throw new BusinessRuleException("The Christmas Wall is turned off for this event");
        }
        String readOnly = null;
        if (!context.organizationActive()) {
            readOnly = "This organization is read-only";
        } else if (event.getStatus() == EventStatus.CANCELLED) {
            readOnly = "This event was cancelled, so its wall is read-only";
        } else if (event.getStatus() == EventStatus.DRAFT) {
            readOnly = "Publish the event to open its wall";
        }
        return new Wall(event, userId, organizer, organizer && context.organizationActive(), readOnly);
    }

    private static Wall writable(Wall w) {
        if (!w.writable()) {
            throw new BusinessRuleException(w.readOnlyReason());
        }
        return w;
    }

    private Wall announcement(UUID eventId, UUID postId, UUID userId) {
        Wall w = writable(wall(eventId, userId, true));
        if (!w.manage()) {
            throw new ApiException(ErrorCode.ACCESS_DENIED, "Only organizers can manage announcements");
        }
        if (postOf(w, postId).type() != PostType.ANNOUNCEMENT) {
            throw new BusinessRuleException("Only announcements can be pinned or archived");
        }
        return w;
    }

    private Wall moderator(UUID eventId, UUID userId) {
        Wall w = wall(eventId, userId, false);
        if (!w.manage()) {
            throw new ApiException(ErrorCode.ACCESS_DENIED, "Only organizers can moderate the Christmas Wall");
        }
        return w;
    }

    private boolean isApproved(UUID eventId, UUID userId) {
        return participants.findByEventIdAndUserId(eventId, userId).map(p -> p.getStatus() == ParticipantStatus.APPROVED).orElse(false);
    }

    /** A post of this event, hidden or not. Anything else is 404. */
    private PostRow postOf(Wall w, UUID postId) {
        return store.post(postId, w.userId()).filter(p -> p.eventId().equals(w.eventId())).orElseThrow(() -> new ResourceNotFoundException("Post"));
    }

    /** A post that participants can see; hidden posts are 404 for everyone outside moderation. */
    private PostRow visiblePost(Wall w, UUID postId) {
        PostRow post = postOf(w, postId);
        if (post.hidden()) {
            throw new ResourceNotFoundException("Post");
        }
        return post;
    }

    private CommentRow commentOf(Wall w, UUID commentId) {
        return store.comment(commentId).filter(c -> c.eventId().equals(w.eventId())).orElseThrow(() -> new ResourceNotFoundException("Comment"));
    }

    // ------------------------------------------------------------------ mapping

    private Post view(PostRow r, Wall w) {
        boolean mine = r.authorId().equals(w.userId());
        boolean announcement = r.type() == PostType.ANNOUNCEMENT;
        return new Post(
                r.id(),
                r.type(),
                r.title(),
                r.body(),
                r.anonymous(),
                author(r.anonymous(), r.authorId(), r.authorName(), r.hasAvatar()),
                r.imageKey() == null ? null : new Image(r.imageWidth(), r.imageHeight()),
                r.pinnedAt() != null,
                r.archivedAt() != null,
                r.likeCount(),
                r.liked(),
                r.commentCount(),
                r.createdAt(),
                r.editedAt(),
                mine,
                w.writable() && !r.hidden() && (announcement ? w.manage() : mine),
                mine || w.manage(),
                announcement && w.manage() && w.writable());
    }

    private Comment view(CommentRow r, Wall w) {
        boolean mine = r.authorId().equals(w.userId());
        return new Comment(r.id(), r.postId(), r.body(), r.anonymous(), author(r.anonymous(), r.authorId(), r.authorName(), r.hasAvatar()),
                r.createdAt(), mine, mine || w.manage());
    }

    /** Anonymous content never carries anything that identifies its author. */
    private static Author author(boolean anonymous, UUID userId, String name, boolean hasAvatar) {
        return anonymous ? null : new Author(userId, name, hasAvatar);
    }

    // ------------------------------------------------------------------ helpers

    private void deleteAfterCommit(String key) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                storage.delete(key);
            }
        });
    }

    private static String title(String raw, boolean announcement) {
        String title = trim(raw);
        if (announcement) {
            if (title.isEmpty()) {
                throw new FieldValidationException("title", "Give the announcement a title");
            }
            return title;
        }
        if (!title.isEmpty()) {
            throw new FieldValidationException("title", "Only announcements have a title");
        }
        return null;
    }

    private static String trim(String value) {
        return value == null ? "" : value.strip();
    }

    private static int clamp(int size, int fallback) {
        return size <= 0 ? fallback : Math.min(size, 50);
    }

    static String encode(Instant createdAt, UUID id) {
        long micros = createdAt.getEpochSecond() * 1_000_000L + createdAt.getNano() / 1_000;
        return Base64.getUrlEncoder().withoutPadding().encodeToString((micros + ":" + id).getBytes(StandardCharsets.UTF_8));
    }

    static Cursor decode(String cursor) {
        if (cursor == null || cursor.isBlank()) {
            return null;
        }
        try {
            String[] parts = new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8).split(":", 2);
            long micros = Long.parseLong(parts[0]);
            Instant at = Instant.ofEpochSecond(Math.floorDiv(micros, 1_000_000L), Math.floorMod(micros, 1_000_000L) * 1_000L);
            return new Cursor(at, UUID.fromString(parts[1]));
        } catch (RuntimeException ex) {
            throw new FieldValidationException("cursor", "Invalid cursor");
        }
    }
}
