package com.wishmas.gifts;

import com.wishmas.wishlists.RecipientWishlistService.RecipientWishlist;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class GiftDtos {

    private GiftDtos() {}

    static final String TEXT = "^[^\\p{Cc}<>]*$";
    static final String MULTILINE = "^(?:[^\\p{Cc}]|[\\n\\r\\t])*$";

    /** Saving details never changes the status, except that choosing a gift moves NOT_STARTED to PLANNING. */
    public record GiftRequest(
            UUID wishlistItemId,
            @Size(max = 150) @Pattern(regexp = TEXT, message = "contains invalid characters") String name,
            @Size(max = 1000) @Pattern(regexp = MULTILINE, message = "contains invalid characters") String description,
            @DecimalMin("0") @DecimalMax("1000000") @Digits(integer = 7, fraction = 2) BigDecimal estimatedPrice,
            @Pattern(regexp = "^[A-Z]{3}$", message = "must be a 3-letter currency code") String currency,
            @Size(max = 2000) String productUrl,
            @Size(max = 1000) @Pattern(regexp = MULTILINE, message = "contains invalid characters") String privateNotes) {}

    public record StatusRequest(@NotNull Gift.Status status) {}

    public enum BudgetCheck { NO_LIMIT, NO_PRICE, WITHIN, BELOW_MINIMUM, ABOVE_MAXIMUM, OTHER_CURRENCY }

    public record Budget(boolean hasLimit, BigDecimal minimum, BigDecimal maximum, String currency) {}

    public record GiftView(
            Gift.Status status,
            UUID wishlistItemId,
            String name,
            String description,
            BigDecimal estimatedPrice,
            String currency,
            String productUrl,
            String privateNotes,
            Instant statusChangedAt,
            Instant receivedConfirmedAt,
            Instant updatedAt) {}

    /** The Santa's own view. {@code gift} is null until something is saved (status NOT_STARTED). */
    public record MyGift(
            boolean participating,
            boolean matched,
            String recipientName,
            GiftView gift,
            Budget budget,
            BudgetCheck budgetCheck,
            boolean editable,
            String readOnlyReason,
            boolean canMarkExchanged,
            Instant purchaseDeadline,
            Instant exchangeAt,
            RecipientWishlist recipientWishlist) {}

    public enum Stage { NOT_MATCHED, PREPARING, ON_ITS_WAY, DELIVERED, EXCHANGED }

    /** The recipient's view: progress only. Gift details appear only once the event is revealed. */
    public record IncomingGift(
            Stage stage,
            boolean receivedConfirmed,
            boolean canConfirmReceived,
            boolean revealed,
            String giftName,
            String giftDescription,
            Instant exchangeAt) {}

    public record StatusCount(Gift.Status status, long count) {}

    /** Organizers only: counts, never who gives what to whom. */
    public record Progress(long assignments, List<StatusCount> byStatus, long purchasedOrLater, long receivedConfirmed, long overBudget) {}
}
