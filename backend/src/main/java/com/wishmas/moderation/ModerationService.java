package com.wishmas.moderation;

import com.wishmas.admin.AccountSuspension;
import com.wishmas.audit.AuditAction;
import com.wishmas.audit.AuditEntry;
import com.wishmas.audit.AuditLog;
import com.wishmas.audit.AuditReader;
import com.wishmas.common.api.PageResponse;
import com.wishmas.common.exception.BusinessRuleException;
import com.wishmas.common.exception.ConflictException;
import com.wishmas.common.exception.FieldValidationException;
import com.wishmas.common.exception.ResourceNotFoundException;
import com.wishmas.common.ratelimit.RateLimiter;
import com.wishmas.moderation.ModerationDtos.CaseView;
import com.wishmas.moderation.ModerationDtos.HistoryEntry;
import com.wishmas.moderation.ModerationDtos.Note;
import com.wishmas.moderation.ModerationDtos.Person;
import com.wishmas.moderation.ModerationDtos.QueueItem;
import com.wishmas.moderation.ModerationDtos.Ref;
import com.wishmas.moderation.ModerationDtos.ReportedContent;
import com.wishmas.moderation.ModerationDtos.Resolution;
import com.wishmas.moderation.ModerationDtos.Source;
import com.wishmas.moderation.ModerationDtos.Status;
import com.wishmas.moderation.ModerationDtos.UserReportRequest;
import com.wishmas.security.PlatformAccess;
import com.wishmas.users.PlatformRole;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Platform moderation of reports from chat, the Christmas Wall and user reports.
 *
 * <p>Privacy by default: the queue shows report metadata only. Moderators read a reported item's
 * text only by recording a justification (audited, rate-limited), and only that one item, never
 * the surrounding conversation. Who wrote an anonymous item or a chat message (which could reveal a
 * Secret Santa pairing) is disclosed only to platform admins, with a justification, and audited.
 * Assignment mappings are never available here.
 */
@Service
public class ModerationService {

    private static final Pattern CONTROL = Pattern.compile("[\\p{Cntrl}&&[^\\n]]");
    private static final List<String> ACTIVE = List.of("OPEN", "IN_REVIEW");
    private static final List<String> CLOSED = List.of("RESOLVED", "DISMISSED");

    private final ModerationStore store;
    private final PlatformAccess platform;
    private final AuditLog audit;
    private final AuditReader auditReader;
    private final AccountSuspension suspension;
    private final RateLimiter limiter;
    private final Clock clock;

    ModerationService(
            ModerationStore store,
            PlatformAccess platform,
            AuditLog audit,
            AuditReader auditReader,
            AccountSuspension suspension,
            RateLimiter limiter,
            Clock clock) {
        this.store = store;
        this.platform = platform;
        this.audit = audit;
        this.auditReader = auditReader;
        this.suspension = suspension;
        this.limiter = limiter;
        this.clock = clock;
    }

    // ------------------------------------------------------------------ queue

    @Transactional(readOnly = true)
    public PageResponse<QueueItem> queue(UUID actorId, String view, Source source, int page, int size) {
        platform.requireStaff(actorId);
        List<String> statuses = switch (view == null ? "active" : view) {
            case "active" -> ACTIVE;
            case "closed" -> CLOSED;
            case "all" -> List.of("OPEN", "IN_REVIEW", "RESOLVED", "DISMISSED");
            default -> throw new FieldValidationException("view", "must be active, closed or all");
        };
        PageResponse<ModerationStore.Row> rows = store.queue(statuses, source == null ? null : source.name(), Math.max(0, page),
                Math.min(Math.max(size, 1), 100));
        return new PageResponse<>(rows.items().stream().map(ModerationService::item).toList(), rows.page(), rows.size(),
                rows.totalItems(), rows.totalPages(), rows.hasNext());
    }

    @Transactional(readOnly = true)
    public CaseView view(UUID actorId, Source source, UUID reportId) {
        PlatformRole role = platform.requireStaff(actorId);
        ModerationStore.Row row = find(source, reportId);
        List<Note> notes = store.notes(source, reportId).stream()
                .map(n -> new Note(n.id(), n.authorId() == null ? null : new Person(n.authorId(), n.authorName(), null), n.body(), n.createdAt()))
                .toList();
        List<HistoryEntry> history = auditReader.forTarget(source.name(), reportId).stream().map(ModerationService::history).toList();
        return new CaseView(item(row), notes, history, role == PlatformRole.PLATFORM_ADMIN);
    }


    // ------------------------------------------------------------------ actions

    @Transactional
    public CaseView setStatus(UUID actorId, Source source, UUID reportId, Status status, Resolution resolution, String note) {
        platform.requireStaff(actorId);
        ModerationStore.Row row = find(source, reportId);
        if (status == Status.RESOLVED && resolution == null) {
            throw new FieldValidationException("resolution", "Choose how the report was resolved");
        }
        if (resolution == Resolution.CONTENT_HIDDEN || resolution == Resolution.USER_SUSPENDED) {
            throw new FieldValidationException("resolution", "Use the hide or suspend action, which records this resolution itself");
        }
        if (status != Status.RESOLVED && resolution != null) {
            throw new FieldValidationException("resolution", "A resolution is only set when resolving");
        }
        UUID assignee = status == Status.IN_REVIEW ? actorId : row.assigneeId();
        Instant now = Instant.now(clock);
        store.saveReview(source, reportId, status.name(), resolution == null ? null : resolution.name(), assignee, actorId, now);
        String text = cleanNote(note);
        if (text != null) {
            store.addNote(source, reportId, actorId, text, now);
        }
        audit.of(AuditAction.MODERATION_STATUS_CHANGED, actorId).target(source.name(), reportId).organization(row.organizationId()).event(row.eventId())
                .detail("from", row.reviewStatus()).detail("to", status).detail("resolution", resolution).record();
        return view(actorId, source, reportId);
    }

    @Transactional
    public CaseView addNote(UUID actorId, Source source, UUID reportId, String body) {
        platform.requireStaff(actorId);
        ModerationStore.Row row = find(source, reportId);
        String text = cleanNote(body);
        if (text == null) {
            throw new FieldValidationException("body", "Write a note first");
        }
        store.addNote(source, reportId, actorId, text, Instant.now(clock));
        audit.of(AuditAction.MODERATION_NOTE_ADDED, actorId).target(source.name(), reportId).organization(row.organizationId()).record();
        return view(actorId, source, reportId);
    }

    /** The reported item's text, after a recorded justification. Never the surrounding conversation. */
    @Transactional
    public ReportedContent content(UUID actorId, Source source, UUID reportId, String justification) {
        platform.requireStaff(actorId);
        ModerationStore.Row row = find(source, reportId);
        if (source == Source.USER) {
            throw new BusinessRuleException("User reports have no reported content; see the reporter's details");
        }
        limiter.hit("moderation:content", actorId.toString(), 60, Duration.ofHours(1));
        ModerationStore.Content content = store.content(source, reportId).orElseThrow(() -> new ResourceNotFoundException("Reported content"));
        audit.of(AuditAction.MODERATION_CONTENT_VIEWED, actorId).target(source.name(), reportId).organization(row.organizationId()).event(row.eventId())
                .detail("justification", justification.strip()).record();
        return new ReportedContent(content.title(), content.body(), content.createdAt(), content.hidden());
    }

    /**
     * Admins only: who wrote a chat message or an anonymous wall item. For chat this can reveal a
     * Secret Santa pairing to the admin, so it is justified, audited and never shown to moderators.
     */
    @Transactional
    public Person revealAuthor(UUID actorId, Source source, UUID reportId, String justification) {
        platform.requireAdmin(actorId);
        ModerationStore.Row row = find(source, reportId);
        limiter.hit("moderation:identity", actorId.toString(), 20, Duration.ofHours(1));
        UUID author = store.author(source, reportId).orElseThrow(() -> new ResourceNotFoundException("Reported content"));
        audit.of(AuditAction.MODERATION_IDENTITY_REVEALED, actorId).target(source.name(), reportId).organization(row.organizationId())
                .event(row.eventId()).detail("justification", justification.strip()).record();
        return new Person(author, store.userName(author).orElse("A user"), null);
    }

    /** Hides reported wall content and resolves the case. */
    @Transactional
    public CaseView hide(UUID actorId, Source source, UUID reportId, String note) {
        platform.requireStaff(actorId);
        ModerationStore.Row row = find(source, reportId);
        if (source != Source.WALL_POST && source != Source.WALL_COMMENT) {
            throw new BusinessRuleException("Only Christmas Wall posts and comments can be hidden");
        }
        Instant now = Instant.now(clock);
        if (!store.hide(source, reportId, actorId, now)) {
            throw new ConflictException("This content is already hidden");
        }
        store.saveReview(source, reportId, Status.RESOLVED.name(), Resolution.CONTENT_HIDDEN.name(), actorId, actorId, now);
        String text = cleanNote(note);
        if (text != null) {
            store.addNote(source, reportId, actorId, text, now);
        }
        audit.of(AuditAction.MODERATION_CONTENT_HIDDEN, actorId).target(source.name(), reportId).organization(row.organizationId())
                .event(row.eventId()).record();
        return view(actorId, source, reportId);
    }

    /** Admins only: suspends the reported user / author without disclosing who it is, and resolves the case. */
    @Transactional
    public CaseView suspendAuthor(UUID actorId, Source source, UUID reportId, String reason) {
        platform.requireAdmin(actorId);
        find(source, reportId);
        UUID author = store.author(source, reportId).orElseThrow(() -> new ResourceNotFoundException("Reported content"));
        suspension.suspend(actorId, author, reason, "MODERATION:" + source.name());
        Instant now = Instant.now(clock);
        store.saveReview(source, reportId, Status.RESOLVED.name(), Resolution.USER_SUSPENDED.name(), actorId, actorId, now);
        store.addNote(source, reportId, actorId, "Account suspended: " + reason.strip(), now);
        return view(actorId, source, reportId);
    }

    // ------------------------------------------------------------------ user reports

    @Transactional
    public void reportUser(UUID reporterId, UUID reportedId, UserReportRequest request) {
        if (reporterId.equals(reportedId)) {
            throw new BusinessRuleException("You can't report yourself");
        }
        if (!store.sharesOrganization(request.organizationId(), reporterId, reportedId)) {
            // Same answer whether the user exists or not.
            throw new ResourceNotFoundException("User");
        }
        limiter.hit("moderation:user-report", reporterId.toString(), 10, Duration.ofDays(1));
        if (store.hasOpenReport(reporterId, reportedId)) {
            throw new ConflictException("You have already reported this person. Our team is looking into it.");
        }
        String details = request.details() == null ? null : CONTROL.matcher(request.details().strip()).replaceAll("");
        UUID id = store.insertUserReport(reportedId, reporterId, request.organizationId(), request.reason().name(),
                details == null || details.isEmpty() ? null : details, Instant.now(clock));
        audit.of(AuditAction.USER_REPORTED, reporterId).target(Source.USER.name(), id).organization(request.organizationId())
                .detail("reason", request.reason()).record();
    }

    // ------------------------------------------------------------------ helpers

    private ModerationStore.Row find(Source source, UUID reportId) {
        return store.find(source, reportId).orElseThrow(() -> new ResourceNotFoundException("Report"));
    }

    private static QueueItem item(ModerationStore.Row r) {
        boolean wall = r.source() == Source.WALL_POST || r.source() == Source.WALL_COMMENT;
        return new QueueItem(
                r.source(),
                r.id(),
                r.reason(),
                r.details(),
                r.createdAt(),
                Status.valueOf(r.reviewStatus()),
                r.resolution() == null ? null : Resolution.valueOf(r.resolution()),
                r.assigneeId() == null ? null : new Person(r.assigneeId(), r.assigneeName(), null),
                r.reporterId() == null ? null : new Person(r.reporterId(), r.reporterName(), r.reporterStatus()),
                r.subjectId() == null ? null : new Person(r.subjectId(), r.subjectName(), r.subjectStatus()),
                r.organizationId() == null ? null : new Ref(r.organizationId(), r.organizationName()),
                r.eventId() == null ? null : new Ref(r.eventId(), r.eventName()),
                wall ? r.localStatus() : null,
                r.notes(),
                r.source() != Source.USER,
                wall,
                r.source() != Source.USER && r.subjectId() == null);
    }

    private static HistoryEntry history(AuditEntry e) {
        return new HistoryEntry(e.action(), e.actorUserId() == null ? null : new Person(e.actorUserId(), e.actorName(), null), e.occurredAt(), e.details());
    }

    private static String cleanNote(String raw) {
        if (raw == null) {
            return null;
        }
        String text = CONTROL.matcher(raw.replace("\r\n", "\n")).replaceAll("").strip();
        return text.isEmpty() ? null : text.length() > 2000 ? text.substring(0, 2000) : text;
    }
}
