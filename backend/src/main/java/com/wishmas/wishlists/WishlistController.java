package com.wishmas.wishlists;

import com.wishmas.config.OpenApiConfig;
import com.wishmas.security.CurrentUser;
import com.wishmas.wishlists.WishlistDtos.EventWishlistStatus;
import com.wishmas.wishlists.WishlistDtos.ItemRequest;
import com.wishmas.wishlists.WishlistDtos.MyWishlist;
import com.wishmas.wishlists.WishlistDtos.ReorderRequest;
import com.wishmas.wishlists.WishlistDtos.WishlistRequest;
import com.wishmas.wishlists.WishlistDtos.WishlistView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Wishlists", description = "A participant's private wishlist for an event")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME)
public class WishlistController {

    private final WishlistService service;

    public WishlistController(WishlistService service) {
        this.service = service;
    }

    @PostMapping("/api/v1/events/{eventId}/wishlists")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create the caller's wishlist (confirmed participants)")
    public WishlistView create(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId, @Valid @RequestBody WishlistRequest request) {
        return service.create(eventId, CurrentUser.id(jwt), request);
    }

    @GetMapping("/api/v1/events/{eventId}/wishlists/me")
    @Operation(summary = "The caller's wishlist (null until created) and whether it can be edited")
    public MyWishlist mine(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId) {
        return service.mine(eventId, CurrentUser.id(jwt));
    }

    @PutMapping("/api/v1/events/{eventId}/wishlists/me")
    public WishlistView update(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId, @Valid @RequestBody WishlistRequest request) {
        return service.update(eventId, CurrentUser.id(jwt), request);
    }

    @PostMapping("/api/v1/events/{eventId}/wishlists/me/items")
    @ResponseStatus(HttpStatus.CREATED)
    public WishlistView addItem(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId, @Valid @RequestBody ItemRequest request) {
        return service.addItem(eventId, CurrentUser.id(jwt), request);
    }

    @PutMapping("/api/v1/wishlists/{wishlistId}/items/{itemId}")
    public WishlistView updateItem(
            @AuthenticationPrincipal Jwt jwt, @PathVariable UUID wishlistId, @PathVariable UUID itemId, @Valid @RequestBody ItemRequest request) {
        return service.updateItem(wishlistId, itemId, CurrentUser.id(jwt), request);
    }

    @DeleteMapping("/api/v1/wishlists/{wishlistId}/items/{itemId}")
    public WishlistView deleteItem(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID wishlistId, @PathVariable UUID itemId) {
        return service.deleteItem(wishlistId, itemId, CurrentUser.id(jwt));
    }

    @PutMapping("/api/v1/wishlists/{wishlistId}/items/reorder")
    public WishlistView reorder(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID wishlistId, @Valid @RequestBody ReorderRequest request) {
        return service.reorder(wishlistId, CurrentUser.id(jwt), request.itemIds());
    }

    @PostMapping("/api/v1/wishlists/{wishlistId}/complete")
    public WishlistView complete(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID wishlistId) {
        return service.complete(wishlistId, CurrentUser.id(jwt));
    }

    @PostMapping("/api/v1/wishlists/{wishlistId}/reopen")
    public WishlistView reopen(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID wishlistId) {
        return service.reopen(wishlistId, CurrentUser.id(jwt));
    }

    @GetMapping("/api/v1/events/{eventId}/wishlists/status")
    @Operation(summary = "Organizers: wishlist completion per confirmed participant (no contents)")
    public EventWishlistStatus status(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId) {
        return service.status(eventId, CurrentUser.id(jwt));
    }

    @GetMapping("/api/v1/events/{eventId}/wishlists/{wishlistId}")
    @Operation(summary = "Organizers: a wishlist its owner chose to share with organizers")
    public WishlistView shared(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId, @PathVariable UUID wishlistId) {
        return service.sharedWithOrganizers(eventId, wishlistId, CurrentUser.id(jwt));
    }
}
