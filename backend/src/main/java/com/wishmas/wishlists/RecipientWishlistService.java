package com.wishmas.wishlists;

import com.wishmas.wishlists.WishlistDtos.ItemView;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Read-only access to a recipient's wishlist for the matching module. It performs <b>no</b>
 * authorization itself: callers must already have proven that the caller is the recipient's assigned
 * Secret Santa (MatchingAccess does this). Do not call it from anywhere else. The view leaves out
 * anything that would identify the owner beyond what the Santa already knows.
 */
@Service
public class RecipientWishlistService {

    public record RecipientWishlist(
            String title,
            String introduction,
            String preferences,
            String clothingSize,
            String giftNotes,
            boolean completed,
            List<ItemView> items,
            Instant updatedAt) {}

    private final EventWishlistRepository wishlists;
    private final WishlistItemRepository items;

    RecipientWishlistService(EventWishlistRepository wishlists, WishlistItemRepository items) {
        this.wishlists = wishlists;
        this.items = items;
    }

    @Transactional(readOnly = true)
    public Optional<RecipientWishlist> forRecipient(UUID eventId, UUID recipientUserId) {
        return wishlists.findByEventIdAndUserId(eventId, recipientUserId).map(w -> new RecipientWishlist(
                w.getTitle(),
                w.getIntroduction(),
                w.getPreferences(),
                w.getClothingSize(),
                w.getGiftNotes(),
                w.getCompletedAt() != null,
                items.findVisible(w.getId()).stream().map(WishlistService::itemView).toList(),
                w.getUpdatedAt()));
    }

    /** One visible item of the recipient's wishlist (for the Santa's gift selection). Same rule: caller must be the Santa. */
    @Transactional(readOnly = true)
    public Optional<ItemView> item(UUID eventId, UUID recipientUserId, UUID itemId) {
        return wishlists.findByEventIdAndUserId(eventId, recipientUserId)
                .flatMap(w -> items.findVisible(w.getId()).stream().filter(i -> i.getId().equals(itemId)).findFirst())
                .map(WishlistService::itemView);
    }
}
