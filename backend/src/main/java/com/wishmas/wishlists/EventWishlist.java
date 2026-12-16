package com.wishmas.wishlists;

import com.wishmas.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** A participant's wishlist for one event. Only its owner changes it; see {@link WishlistService}. */
@Entity
@Table(name = "event_wishlists")
public class EventWishlist extends BaseEntity {

    public enum Visibility {
        /** Only the owner and their assigned Secret Santa. */
        SANTA_ONLY,
        /** Also the event's organizers. */
        SANTA_AND_ORGANIZERS
    }

    @Column(name = "event_id", nullable = false, updatable = false)
    private UUID eventId;

    @Column(name = "participant_id", nullable = false, updatable = false)
    private UUID participantId;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "title", nullable = false)
    private String title;

    @Column(name = "introduction")
    private String introduction;

    @Column(name = "preferences")
    private String preferences;

    @Column(name = "clothing_size")
    private String clothingSize;

    @Column(name = "gift_notes")
    private String giftNotes;

    @Enumerated(EnumType.STRING)
    @Column(name = "visibility", nullable = false)
    private Visibility visibility = Visibility.SANTA_ONLY;

    @Column(name = "completed_at")
    private Instant completedAt;

    protected EventWishlist() {}

    EventWishlist(UUID eventId, UUID participantId, UUID userId) {
        this.eventId = eventId;
        this.participantId = participantId;
        this.userId = userId;
    }

    void update(String title, String introduction, String preferences, String clothingSize, String giftNotes, Visibility visibility) {
        this.title = title;
        this.introduction = introduction;
        this.preferences = preferences;
        this.clothingSize = clothingSize;
        this.giftNotes = giftNotes;
        this.visibility = visibility;
    }

    void setCompletedAt(Instant completedAt) {
        this.completedAt = completedAt;
    }

    public UUID getEventId() { return eventId; }

    public UUID getParticipantId() { return participantId; }

    public UUID getUserId() { return userId; }

    public String getTitle() { return title; }

    public String getIntroduction() { return introduction; }

    public String getPreferences() { return preferences; }

    public String getClothingSize() { return clothingSize; }

    public String getGiftNotes() { return giftNotes; }

    public Visibility getVisibility() { return visibility; }

    public Instant getCompletedAt() { return completedAt; }
}
