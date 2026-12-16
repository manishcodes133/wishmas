package com.wishmas.events;

import com.wishmas.common.validation.ValidTimeZone;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Create / update an event. Explicit DTO: there is no status, organization, creator, slug or id here,
 * so none of those can be changed through it (unknown JSON properties are ignored).
 *
 * <p>Date-times are LOCAL to {@code timeZone} (e.g. {@code 2026-12-20T18:00}); the server converts
 * them to UTC instants and rejects times that do not exist in that zone (daylight-saving gaps).
 */
@Schema(name = "EventRequest")
public record EventRequest(
        @NotBlank @Size(min = 3, max = 120) @Pattern(regexp = EventInput.TEXT, message = "contains invalid characters") String name,
        @Size(max = 2000) @Pattern(regexp = EventInput.MULTILINE, message = "contains invalid characters") String description,
        @NotNull EventType eventType,
        @Size(max = 500) @Pattern(regexp = EventInput.HTTPS_URL, message = "must be an https:// link") String coverImageUrl,
        @Size(max = 1000) @Pattern(regexp = EventInput.MULTILINE, message = "contains invalid characters") String customMessage,
        @NotBlank @ValidTimeZone String timeZone,
        Boolean hasBudgetLimit,
        @DecimalMin(value = "0", message = "cannot be negative") @DecimalMax("1000000") @Digits(integer = 7, fraction = 2) BigDecimal minimumBudget,
        @DecimalMin(value = "0", message = "cannot be negative") @DecimalMax("1000000") @Digits(integer = 7, fraction = 2) BigDecimal maximumBudget,
        @Pattern(regexp = "^[A-Z]{3}$", message = "must be a 3-letter ISO currency code") String currency,
        LocalDateTime registrationOpensAt,
        LocalDateTime registrationClosesAt,
        @Min(2) @Max(10000) Integer participantLimit,
        @Min(2) @Max(10000) Integer minimumParticipants,
        Boolean allowSelfRegistration,
        Boolean requireOrganizerApproval,
        Boolean allowLateRegistration,
        Boolean allowMemberWithdrawal,
        LocalDateTime matchingScheduledAt,
        LocalDateTime giftPurchaseDeadline,
        LocalDateTime giftExchangeAt,
        LocalDateTime revealScheduledAt,
        Boolean requireWishlist,
        Boolean allowAnonymousChat,
        Boolean allowWishlistUpdatesAfterMatching,
        @Schema(description = "Christmas Wall on (default true); can change at any stage") Boolean wallEnabled,
        @Schema(description = "Anonymous wall posts and comments allowed (default false)") Boolean allowAnonymousWallPosts,
        @Schema(description = "Create only: publish immediately instead of saving a draft") Boolean publish) {

    static boolean flag(Boolean value, boolean fallback) {
        return value == null ? fallback : value;
    }
}
