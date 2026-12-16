package com.wishmas.gifts;

import com.wishmas.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** The Santa's private record of the gift for one matching assignment. Never exposed as an entity. */
@Entity
@Table(name = "gifts")
public class Gift extends BaseEntity {

    public enum Status {
        NOT_STARTED, PLANNING, SELECTED, PURCHASED, SHIPPED, DELIVERED, EXCHANGED;

        boolean needsName() {
            return ordinal() >= SELECTED.ordinal();
        }

        boolean isAtLeast(Status other) {
            return ordinal() >= other.ordinal();
        }
    }

    @Column(name = "event_id", nullable = false, updatable = false)
    private UUID eventId;

    @Column(name = "assignment_id", nullable = false, updatable = false)
    private UUID assignmentId;

    @Column(name = "giver_participant_id", nullable = false, updatable = false)
    private UUID giverParticipantId;

    @Column(name = "recipient_participant_id", nullable = false, updatable = false)
    private UUID recipientParticipantId;

    @Column(name = "giver_user_id", nullable = false, updatable = false)
    private UUID giverUserId;

    @Column(name = "wishlist_item_id")
    private UUID wishlistItemId;

    @Column(name = "name")
    private String name;

    @Column(name = "description")
    private String description;

    @Column(name = "estimated_price")
    private BigDecimal estimatedPrice;

    @Column(name = "currency", length = 3)
    @JdbcTypeCode(SqlTypes.CHAR)
    private String currency;

    @Column(name = "product_url")
    private String productUrl;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private Status status = Status.NOT_STARTED;

    @Column(name = "private_notes")
    private String privateNotes;

    @Column(name = "status_changed_at", nullable = false)
    private Instant statusChangedAt;

    @Column(name = "received_confirmed_at")
    private Instant receivedConfirmedAt;

    protected Gift() {}

    Gift(UUID eventId, UUID assignmentId, UUID giverParticipantId, UUID recipientParticipantId, UUID giverUserId, Instant now) {
        this.eventId = eventId;
        this.assignmentId = assignmentId;
        this.giverParticipantId = giverParticipantId;
        this.recipientParticipantId = recipientParticipantId;
        this.giverUserId = giverUserId;
        this.statusChangedAt = now;
    }

    void updateDetails(UUID wishlistItemId, String name, String description, BigDecimal estimatedPrice, String currency, String productUrl, String privateNotes) {
        this.wishlistItemId = wishlistItemId;
        this.name = name;
        this.description = description;
        this.estimatedPrice = estimatedPrice;
        this.currency = estimatedPrice == null ? null : currency;
        this.productUrl = productUrl;
        this.privateNotes = privateNotes;
    }

    void changeStatus(Status status, Instant now) {
        if (this.status != status) {
            this.status = status;
            this.statusChangedAt = now;
        }
    }

    void confirmReceived(Instant now) {
        if (receivedConfirmedAt == null) {
            receivedConfirmedAt = now;
        }
        // An untracked gift (no name) keeps its status; only the receipt is recorded.
        if (name != null && !status.isAtLeast(Status.DELIVERED)) {
            changeStatus(Status.DELIVERED, now);
        }
    }

    public UUID getEventId() {
        return eventId;
    }

    public UUID getAssignmentId() {
        return assignmentId;
    }

    public UUID getGiverUserId() {
        return giverUserId;
    }

    public UUID getWishlistItemId() {
        return wishlistItemId;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public BigDecimal getEstimatedPrice() {
        return estimatedPrice;
    }

    public String getCurrency() {
        return currency;
    }

    public String getProductUrl() {
        return productUrl;
    }

    public Status getStatus() {
        return status;
    }

    public String getPrivateNotes() {
        return privateNotes;
    }

    public Instant getStatusChangedAt() {
        return statusChangedAt;
    }

    public Instant getReceivedConfirmedAt() {
        return receivedConfirmedAt;
    }
}
