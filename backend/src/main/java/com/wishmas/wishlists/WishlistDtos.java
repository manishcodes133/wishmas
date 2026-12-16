package com.wishmas.wishlists;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class WishlistDtos {

    private WishlistDtos() {}

    static final String TEXT = "^[^\\p{Cc}<>]*$";
    static final String MULTILINE = "^[^<>\\p{Cc}]*(?:[\\r\\n]+[^<>\\p{Cc}]*)*$";

    public record WishlistRequest(
            @NotBlank @Size(max = 120) @Pattern(regexp = TEXT, message = "contains invalid characters") String title,
            @Size(max = 1000) @Pattern(regexp = MULTILINE, message = "contains invalid characters") String introduction,
            @Size(max = 1000) @Pattern(regexp = MULTILINE, message = "contains invalid characters") String preferences,
            @Size(max = 100) @Pattern(regexp = TEXT, message = "contains invalid characters") String clothingSize,
            @Size(max = 1000) @Pattern(regexp = MULTILINE, message = "contains invalid characters") String giftNotes,
            EventWishlist.Visibility visibility) {}

    public record ItemRequest(
            @NotBlank @Size(max = 150) @Pattern(regexp = TEXT, message = "contains invalid characters") String productName,
            @Size(max = 1000) @Pattern(regexp = MULTILINE, message = "contains invalid characters") String description,
            @Size(max = 2000) String productUrl,
            @Size(max = 2000) String imageUrl,
            @DecimalMin("0") @DecimalMax("1000000") @Digits(integer = 7, fraction = 2) BigDecimal estimatedPrice,
            @Pattern(regexp = "^[A-Z]{3}$", message = "must be a 3-letter ISO currency code") String currency,
            @Size(max = 60) @Pattern(regexp = TEXT, message = "contains invalid characters") String category,
            WishlistItem.Priority priority,
            @Size(max = 500) @Pattern(regexp = MULTILINE, message = "contains invalid characters") String notes,
            WishlistItem.Status status) {}

    public record ReorderRequest(@NotNull @Size(max = WishlistService.MAX_ITEMS) List<UUID> itemIds) {}

    public record ItemView(
            UUID id,
            String productName,
            String description,
            String productUrl,
            String imageUrl,
            BigDecimal estimatedPrice,
            String currency,
            String category,
            WishlistItem.Priority priority,
            String notes,
            int position,
            WishlistItem.Status status) {}

    public record WishlistView(
            UUID id,
            UUID eventId,
            String title,
            String introduction,
            String preferences,
            String clothingSize,
            String giftNotes,
            EventWishlist.Visibility visibility,
            boolean completed,
            Instant completedAt,
            List<ItemView> items,
            boolean editable,
            String editBlockedReason,
            int maxItems,
            Instant updatedAt) {}

    /** The caller's wishlist (null until created) and whether they may create or edit one. */
    public record MyWishlist(WishlistView wishlist, boolean canCreate, String blockedReason, String defaultCurrency) {}

    /** What organizers see: completion only, never contents (unless the owner shared with organizers). */
    public record ParticipantWishlistStatus(UUID participantId, String name, boolean hasWishlist, int itemCount, boolean completed, UUID sharedWishlistId) {}

    public record EventWishlistStatus(int participants, int withWishlist, int completed, List<ParticipantWishlistStatus> entries) {}
}
