package com.wishmas.wishlists;

import com.wishmas.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** One wished-for product. Links are references only; Wishmas never buys, scrapes or verifies them. */
@Entity
@Table(name = "wishlist_items")
public class WishlistItem extends BaseEntity {

    public enum Priority { HIGH, MEDIUM, LOW }

    /** REMOVED items are deleted from the owner's point of view but kept for gift tracking. */
    public enum Status { ACTIVE, PURCHASED, REMOVED }

    @Column(name = "wishlist_id", nullable = false, updatable = false)
    private UUID wishlistId;

    @Column(name = "product_name", nullable = false)
    private String productName;

    @Column(name = "description")
    private String description;

    @Column(name = "product_url")
    private String productUrl;

    @Column(name = "image_url")
    private String imageUrl;

    @Column(name = "estimated_price")
    private BigDecimal estimatedPrice;

    @Column(name = "currency", length = 3)
    @JdbcTypeCode(SqlTypes.CHAR)
    private String currency;

    @Column(name = "category")
    private String category;

    @Enumerated(EnumType.STRING)
    @Column(name = "priority", nullable = false)
    private Priority priority = Priority.MEDIUM;

    @Column(name = "notes")
    private String notes;

    @Column(name = "position", nullable = false)
    private int position;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private Status status = Status.ACTIVE;

    protected WishlistItem() {}

    WishlistItem(UUID wishlistId, int position) {
        this.wishlistId = wishlistId;
        this.position = position;
    }

    void update(String productName, String description, String productUrl, String imageUrl, BigDecimal estimatedPrice,
                String currency, String category, Priority priority, String notes, Status status) {
        this.productName = productName;
        this.description = description;
        this.productUrl = productUrl;
        this.imageUrl = imageUrl;
        this.estimatedPrice = estimatedPrice;
        this.currency = estimatedPrice == null ? null : currency;
        this.category = category;
        this.priority = priority;
        this.notes = notes;
        this.status = status;
    }

    void setPosition(int position) {
        this.position = position;
    }

    void markRemoved() {
        this.status = Status.REMOVED;
    }

    public UUID getWishlistId() { return wishlistId; }

    public String getProductName() { return productName; }

    public String getDescription() { return description; }

    public String getProductUrl() { return productUrl; }

    public String getImageUrl() { return imageUrl; }

    public BigDecimal getEstimatedPrice() { return estimatedPrice; }

    public String getCurrency() { return currency; }

    public String getCategory() { return category; }

    public Priority getPriority() { return priority; }

    public String getNotes() { return notes; }

    public int getPosition() { return position; }

    public Status getStatus() { return status; }
}
