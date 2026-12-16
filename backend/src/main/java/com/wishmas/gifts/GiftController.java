package com.wishmas.gifts;

import com.wishmas.config.OpenApiConfig;
import com.wishmas.gifts.GiftDtos.GiftRequest;
import com.wishmas.gifts.GiftDtos.IncomingGift;
import com.wishmas.gifts.GiftDtos.MyGift;
import com.wishmas.gifts.GiftDtos.Progress;
import com.wishmas.gifts.GiftDtos.StatusRequest;
import com.wishmas.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/events/{eventId}/gifts")
@Tag(name = "Gifts", description = "Gift preparation. No payments; recipients and organizers never see unrevealed gift details")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME)
public class GiftController {

    private final GiftService gifts;

    public GiftController(GiftService gifts) {
        this.gifts = gifts;
    }

    @GetMapping("/mine")
    @Operation(summary = "The gift I am preparing for my recipient, with budget and their wishlist")
    public ResponseEntity<MyGift> mine(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(gifts.mine(eventId, CurrentUser.id(jwt)));
    }

    @PutMapping("/mine")
    @Operation(summary = "Save gift details (custom or from a wishlist item)")
    public MyGift save(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId, @Valid @RequestBody GiftRequest request) {
        return gifts.save(eventId, CurrentUser.id(jwt), request);
    }

    @PutMapping("/mine/status")
    public MyGift status(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId, @Valid @RequestBody StatusRequest request) {
        return gifts.changeStatus(eventId, CurrentUser.id(jwt), request.status());
    }

    @GetMapping("/incoming")
    @Operation(summary = "Progress of the gift coming to me (details only after the reveal)")
    public ResponseEntity<IncomingGift> incoming(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(gifts.incoming(eventId, CurrentUser.id(jwt)));
    }

    @PostMapping("/incoming/received")
    @Operation(summary = "Confirm I received my gift")
    public IncomingGift received(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId) {
        return gifts.confirmReceived(eventId, CurrentUser.id(jwt));
    }

    @GetMapping("/progress")
    @Operation(summary = "Aggregate gift progress (organizers)")
    public Progress progress(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID eventId) {
        return gifts.progress(eventId, CurrentUser.id(jwt));
    }
}
