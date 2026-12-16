package com.wishmas.wishlists;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface WishlistItemRepository extends JpaRepository<WishlistItem, UUID> {

    Optional<WishlistItem> findByIdAndWishlistId(UUID id, UUID wishlistId);

    @Query("""
            select i from WishlistItem i
            where i.wishlistId = :wishlistId and i.status <> com.wishmas.wishlists.WishlistItem.Status.REMOVED
            order by i.position, i.createdAt
            """)
    List<WishlistItem> findVisible(@Param("wishlistId") UUID wishlistId);

    @Query("""
            select i.wishlistId, count(i) from WishlistItem i
            where i.wishlistId in :ids and i.status <> com.wishmas.wishlists.WishlistItem.Status.REMOVED
            group by i.wishlistId
            """)
    List<Object[]> countVisible(@Param("ids") List<UUID> wishlistIds);
}
