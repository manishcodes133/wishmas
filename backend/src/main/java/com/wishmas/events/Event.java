package com.wishmas.events;

import com.wishmas.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.Instant;
import java.util.UUID;

/**
 * A Christmas event of one organization. Timestamps are UTC instants; {@code timeZone} is the IANA
 * zone the organizer works in. The status is only changed by {@link EventLifecycle} (package-private
 * setter) and by the scheduler's guarded SQL. Never serialize this entity; map it to a DTO.
 */
@Entity
@Table(name = "events")
public class Event extends BaseEntity {

    @Column(name = "organization_id", nullable = false, updatable = false)
    private UUID organizationId;

    @Column(name = "created_by_user_id", nullable = false, updatable = false)
    private UUID createdByUserId;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "slug", nullable = false, updatable = false)
    private String slug;

    @Column(name = "description")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false)
    private EventType type;

    @Column(name = "cover_image_url")
    private String coverImageUrl;

    @Column(name = "custom_message")
    private String customMessage;

    @Column(name = "time_zone", nullable = false)
    private String timeZone;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private EventStatus status = EventStatus.DRAFT;

    @Column(name = "has_budget_limit", nullable = false)
    private boolean hasBudgetLimit;

    @Column(name = "minimum_budget")
    private BigDecimal minimumBudget;

    @Column(name = "maximum_budget")
    private BigDecimal maximumBudget;

    @Column(name = "currency", length = 3)
    @JdbcTypeCode(SqlTypes.CHAR)
    private String currency;

    @Column(name = "registration_opens_at")
    private Instant registrationOpensAt;

    @Column(name = "registration_closes_at")
    private Instant registrationClosesAt;

    @Column(name = "participant_limit")
    private Integer participantLimit;

    @Column(name = "minimum_participants", nullable = false)
    private int minimumParticipants = 3;

    @Column(name = "allow_self_registration", nullable = false)
    private boolean allowSelfRegistration = true;

    @Column(name = "require_organizer_approval", nullable = false)
    private boolean requireOrganizerApproval;

    @Column(name = "allow_late_registration", nullable = false)
    private boolean allowLateRegistration;

    @Column(name = "allow_member_withdrawal", nullable = false)
    private boolean allowMemberWithdrawal = true;

    @Column(name = "matching_scheduled_at")
    private Instant matchingScheduledAt;

    @Column(name = "gift_purchase_deadline")
    private Instant giftPurchaseDeadline;

    @Column(name = "gift_exchange_at")
    private Instant giftExchangeAt;

    @Column(name = "reveal_scheduled_at")
    private Instant revealScheduledAt;

    @Column(name = "require_wishlist", nullable = false)
    private boolean requireWishlist;

    @Column(name = "allow_anonymous_chat", nullable = false)
    private boolean allowAnonymousChat = true;

    @Column(name = "allow_wishlist_updates_after_matching", nullable = false)
    private boolean allowWishlistUpdatesAfterMatching = true;

    @Column(name = "wall_enabled", nullable = false)
    private boolean wallEnabled = true;

    @Column(name = "allow_anonymous_wall_posts", nullable = false)
    private boolean allowAnonymousWallPosts;

    @Column(name = "published_at")
    private Instant publishedAt;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @Column(name = "cancelled_by_user_id")
    private UUID cancelledByUserId;

    @Column(name = "cancellation_reason")
    private String cancellationReason;

    protected Event() {}

    public Event(UUID organizationId, UUID createdByUserId, String slug) {
        this.organizationId = organizationId;
        this.createdByUserId = createdByUserId;
        this.slug = slug;
    }

    // ---- lifecycle (EventLifecycle only) ----

    void setStatus(EventStatus status) {
        this.status = status;
    }

    void markPublished(Instant at) {
        this.publishedAt = at;
    }

    void markCancelled(UUID by, String reason, Instant at) {
        this.cancelledByUserId = by;
        this.cancellationReason = reason;
        this.cancelledAt = at;
    }

    // ---- configuration (EventService applies validated input) ----

    void applyBasics(String name, String description, EventType type, String coverImageUrl, String customMessage) {
        this.name = name;
        this.description = description;
        this.type = type;
        this.coverImageUrl = coverImageUrl;
        this.customMessage = customMessage;
    }

    void applyBudget(boolean hasBudgetLimit, BigDecimal minimumBudget, BigDecimal maximumBudget, String currency) {
        this.hasBudgetLimit = hasBudgetLimit;
        this.minimumBudget = hasBudgetLimit ? minimumBudget : null;
        this.maximumBudget = hasBudgetLimit ? maximumBudget : null;
        this.currency = hasBudgetLimit ? currency : null;
    }

    void applyRegistration(
            Instant opensAt,
            Instant closesAt,
            Integer participantLimit,
            int minimumParticipants,
            boolean allowSelfRegistration,
            boolean requireOrganizerApproval,
            boolean allowLateRegistration,
            boolean allowMemberWithdrawal) {
        this.registrationOpensAt = opensAt;
        this.registrationClosesAt = closesAt;
        this.participantLimit = participantLimit;
        this.minimumParticipants = minimumParticipants;
        this.allowSelfRegistration = allowSelfRegistration;
        this.requireOrganizerApproval = requireOrganizerApproval;
        this.allowLateRegistration = allowLateRegistration;
        this.allowMemberWithdrawal = allowMemberWithdrawal;
    }

    void applySchedule(String timeZone, Instant matchingAt, Instant purchaseDeadline, Instant exchangeAt, Instant revealAt) {
        this.timeZone = timeZone;
        this.matchingScheduledAt = matchingAt;
        this.giftPurchaseDeadline = purchaseDeadline;
        this.giftExchangeAt = exchangeAt;
        this.revealScheduledAt = revealAt;
    }

    void applyParticipation(boolean requireWishlist, boolean allowAnonymousChat, boolean allowWishlistUpdatesAfterMatching) {
        this.requireWishlist = requireWishlist;
        this.allowAnonymousChat = allowAnonymousChat;
        this.allowWishlistUpdatesAfterMatching = allowWishlistUpdatesAfterMatching;
    }

    /** Christmas Wall settings; unlike the other participation flags they can change at any stage. */
    void applyWall(boolean wallEnabled, boolean allowAnonymousWallPosts) {
        this.wallEnabled = wallEnabled;
        this.allowAnonymousWallPosts = allowAnonymousWallPosts;
    }

    /**
     * The reveal module moves the reveal date after matching (the event form locks it then). The
     * caller validates it: in the future, after matching, and on or after the gift exchange.
     */
    public void rescheduleReveal(Instant revealAt) {
        this.revealScheduledAt = revealAt;
    }

    // ---- getters ----

    public UUID getOrganizationId() {
        return organizationId;
    }

    public UUID getCreatedByUserId() {
        return createdByUserId;
    }

    public String getName() {
        return name;
    }

    public String getSlug() {
        return slug;
    }

    public String getDescription() {
        return description;
    }

    public EventType getType() {
        return type;
    }

    public String getCoverImageUrl() {
        return coverImageUrl;
    }

    public String getCustomMessage() {
        return customMessage;
    }

    public String getTimeZone() {
        return timeZone;
    }

    public EventStatus getStatus() {
        return status;
    }

    public boolean isHasBudgetLimit() {
        return hasBudgetLimit;
    }

    public BigDecimal getMinimumBudget() {
        return minimumBudget;
    }

    public BigDecimal getMaximumBudget() {
        return maximumBudget;
    }

    public String getCurrency() {
        return currency;
    }

    public Instant getRegistrationOpensAt() {
        return registrationOpensAt;
    }

    public Instant getRegistrationClosesAt() {
        return registrationClosesAt;
    }

    public Integer getParticipantLimit() {
        return participantLimit;
    }

    public int getMinimumParticipants() {
        return minimumParticipants;
    }

    public boolean isAllowSelfRegistration() {
        return allowSelfRegistration;
    }

    public boolean isRequireOrganizerApproval() {
        return requireOrganizerApproval;
    }

    public boolean isAllowLateRegistration() {
        return allowLateRegistration;
    }

    public boolean isAllowMemberWithdrawal() {
        return allowMemberWithdrawal;
    }

    public Instant getMatchingScheduledAt() {
        return matchingScheduledAt;
    }

    public Instant getGiftPurchaseDeadline() {
        return giftPurchaseDeadline;
    }

    public Instant getGiftExchangeAt() {
        return giftExchangeAt;
    }

    public Instant getRevealScheduledAt() {
        return revealScheduledAt;
    }

    public boolean isRequireWishlist() {
        return requireWishlist;
    }

    public boolean isAllowAnonymousChat() {
        return allowAnonymousChat;
    }

    public boolean isWallEnabled() {
        return wallEnabled;
    }

    public boolean isAllowAnonymousWallPosts() {
        return allowAnonymousWallPosts;
    }

    public boolean isAllowWishlistUpdatesAfterMatching() {
        return allowWishlistUpdatesAfterMatching;
    }

    public Instant getPublishedAt() {
        return publishedAt;
    }

    public Instant getCancelledAt() {
        return cancelledAt;
    }

    public UUID getCancelledByUserId() {
        return cancelledByUserId;
    }

    public String getCancellationReason() {
        return cancellationReason;
    }

    @Column(name = "join_link_token_hash")
    private String joinLinkTokenHash;

    @Column(name = "join_link_created_at")
    private Instant joinLinkCreatedAt;

    public String getJoinLinkTokenHash() {
        return joinLinkTokenHash;
    }

    public Instant getJoinLinkCreatedAt() {
        return joinLinkCreatedAt;
    }

    /** Replaces (or, with nulls, disables) the shareable join link. Only the token's hash is kept. */
    public void setJoinLink(String tokenHash, Instant createdAt) {
        this.joinLinkTokenHash = tokenHash;
        this.joinLinkCreatedAt = tokenHash == null ? null : createdAt;
    }
}
