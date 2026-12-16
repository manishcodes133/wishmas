package com.wishmas.gifts;

import com.wishmas.common.api.ApiError.FieldViolation;
import com.wishmas.common.exception.BusinessRuleException;
import com.wishmas.common.exception.FieldValidationException;
import com.wishmas.events.Currencies;
import com.wishmas.events.Event;
import com.wishmas.events.EventAccess;
import com.wishmas.events.EventRepository;
import com.wishmas.events.EventStatus;
import com.wishmas.gifts.GiftDtos.Budget;
import com.wishmas.gifts.GiftDtos.BudgetCheck;
import com.wishmas.gifts.GiftDtos.GiftRequest;
import com.wishmas.gifts.GiftDtos.GiftView;
import com.wishmas.gifts.GiftDtos.IncomingGift;
import com.wishmas.gifts.GiftDtos.MyGift;
import com.wishmas.gifts.GiftDtos.Progress;
import com.wishmas.gifts.GiftDtos.Stage;
import com.wishmas.gifts.GiftDtos.StatusCount;
import com.wishmas.matching.AssignmentService;
import com.wishmas.matching.AssignmentService.CurrentAssignment;
import com.wishmas.participants.EventParticipant;
import com.wishmas.participants.EventParticipantRepository;
import com.wishmas.participants.ParticipantStatus;
import com.wishmas.reveal.RevealPolicy;
import com.wishmas.users.UserRepository;
import com.wishmas.wishlists.RecipientWishlistService;
import com.wishmas.wishlists.WishlistDtos.ItemView;
import com.wishmas.wishlists.WishlistService;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Gift preparation. The Santa manages the record for their current assignment; the recipient sees
 * only a coarse stage (details after the reveal); organizers see aggregate counts. Nothing here takes
 * payments or places orders.
 */
@Service
public class GiftService {

    private static final Set<EventStatus> VISIBLE = EnumSet.of(EventStatus.ACTIVE, EventStatus.REVEAL_PENDING, EventStatus.COMPLETED);
    private static final Set<EventStatus> EDITABLE = EnumSet.of(EventStatus.ACTIVE, EventStatus.REVEAL_PENDING);

    private final GiftRepository gifts;
    private final EventRepository events;
    private final EventAccess access;
    private final EventParticipantRepository participants;
    private final AssignmentService assignments;
    private final RecipientWishlistService wishlists;
    private final UserRepository users;
    private final JdbcTemplate jdbc;
    private final Clock clock;
    private final RevealPolicy reveal;

    GiftService(
            GiftRepository gifts,
            EventRepository events,
            EventAccess access,
            EventParticipantRepository participants,
            AssignmentService assignments,
            RecipientWishlistService wishlists,
            UserRepository users,
            JdbcTemplate jdbc,
            Clock clock,
            RevealPolicy reveal) {
        this.gifts = gifts;
        this.events = events;
        this.access = access;
        this.participants = participants;
        this.assignments = assignments;
        this.wishlists = wishlists;
        this.users = users;
        this.jdbc = jdbc;
        this.clock = clock;
        this.reveal = reveal;
    }

    private record Santa(Event event, EventAccess.Context context, CurrentAssignment assignment) {}

    // ------------------------------------------------------------------ Santa

    @Transactional(readOnly = true)
    public MyGift mine(UUID eventId, UUID userId) {
        Event event = events.findById(eventId).orElseThrow(EventAccess::notFound);
        EventAccess.Context context = access.view(event, userId);
        Budget budget = budgetOf(event);
        boolean participating = isApproved(eventId, userId);
        Optional<CurrentAssignment> assignment = participating && VISIBLE.contains(event.getStatus())
                ? assignments.assignmentOfGiver(eventId, userId)
                : Optional.empty();
        if (assignment.isEmpty()) {
            return new MyGift(participating, false, null, null, budget, BudgetCheck.NO_PRICE, false, null, false,
                    event.getGiftPurchaseDeadline(), event.getGiftExchangeAt(), null);
        }
        Santa santa = new Santa(event, context, assignment.get());
        Optional<Gift> gift = gifts.findByAssignmentId(assignment.get().assignmentId());
        String readOnly = readOnlyReason(santa);
        String recipientName = users.findById(assignment.get().receiverUserId())
                .map(u -> u.getDisplayName() != null && !u.getDisplayName().isBlank() ? u.getDisplayName() : u.getFullName())
                .orElse("Your recipient");
        return new MyGift(
                true,
                true,
                recipientName,
                gift.map(GiftService::view).orElse(null),
                budget,
                gift.map(g -> check(budget, g.getEstimatedPrice(), g.getCurrency())).orElse(BudgetCheck.NO_PRICE),
                readOnly == null,
                readOnly,
                canMarkExchanged(event),
                event.getGiftPurchaseDeadline(),
                event.getGiftExchangeAt(),
                wishlists.forRecipient(eventId, assignment.get().receiverUserId()).orElse(null));
    }

    @Transactional
    public MyGift save(UUID eventId, UUID userId, GiftRequest request) {
        Santa santa = editableSanta(eventId, userId);
        Gift gift = giftFor(santa, userId);
        List<FieldViolation> errors = new ArrayList<>();

        String name = blankToNull(request.name());
        String description = blankToNull(request.description());
        String url = WishlistService.checkedUrl("productUrl", request.productUrl(), false, errors);
        BigDecimal price = request.estimatedPrice();
        String currency = request.currency();
        UUID itemId = request.wishlistItemId();
        if (itemId != null) {
            Optional<ItemView> item = wishlists.item(eventId, santa.assignment().receiverUserId(), itemId);
            if (item.isEmpty()) {
                errors.add(new FieldViolation("wishlistItemId", "This item is no longer on your recipient’s wishlist"));
            } else {
                // Fill blanks from the wishlist item; anything the Santa typed wins.
                ItemView i = item.get();
                name = name != null ? name : i.productName();
                description = description != null ? description : i.description();
                url = url != null ? url : i.productUrl();
                if (price == null && i.estimatedPrice() != null) {
                    price = i.estimatedPrice();
                    currency = i.currency();
                }
            }
        }
        if (price != null) {
            currency = currency != null ? currency : santa.event().getCurrency();
            if (currency == null) {
                errors.add(new FieldViolation("currency", "Choose a currency for the price"));
            } else if (!Currencies.SUPPORTED.contains(currency)) {
                errors.add(new FieldViolation("currency", "This currency is not supported"));
            }
        }
        if (name == null && gift.getStatus().needsName()) {
            errors.add(new FieldViolation("name", "Name the gift you chose"));
        }
        if (!errors.isEmpty()) {
            throw new FieldValidationException(errors);
        }
        gift.updateDetails(itemId, name, description, price, price == null ? null : currency, url, blankToNull(request.privateNotes()));
        if (gift.getStatus() == Gift.Status.NOT_STARTED && (name != null || itemId != null)) {
            gift.changeStatus(Gift.Status.PLANNING, Instant.now(clock));
        }
        gifts.save(gift);
        return mine(eventId, userId);
    }

    @Transactional
    public MyGift changeStatus(UUID eventId, UUID userId, Gift.Status status) {
        Santa santa = editableSanta(eventId, userId);
        Gift gift = giftFor(santa, userId);
        if (status.needsName() && gift.getName() == null) {
            throw new FieldValidationException("status", "Choose and name the gift first");
        }
        if (status == Gift.Status.EXCHANGED && !canMarkExchanged(santa.event())) {
            throw new BusinessRuleException("Gifts can be marked as exchanged from the exchange date on");
        }
        gift.changeStatus(status, Instant.now(clock));
        gifts.save(gift);
        return mine(eventId, userId);
    }

    // ------------------------------------------------------------------ recipient

    @Transactional(readOnly = true)
    public IncomingGift incoming(UUID eventId, UUID userId) {
        Event event = events.findById(eventId).orElseThrow(EventAccess::notFound);
        access.view(event, userId);
        Optional<CurrentAssignment> assignment = isApproved(eventId, userId) && VISIBLE.contains(event.getStatus())
                ? assignments.assignmentOfReceiver(eventId, userId)
                : Optional.empty();
        if (assignment.isEmpty()) {
            return new IncomingGift(Stage.NOT_MATCHED, false, false, false, null, null, event.getGiftExchangeAt());
        }
        Optional<Gift> gift = gifts.findByAssignmentId(assignment.get().assignmentId());
        Gift.Status status = gift.map(Gift::getStatus).orElse(Gift.Status.NOT_STARTED);
        Stage stage = gift.map(Gift::getReceivedConfirmedAt).isPresent() && !status.isAtLeast(Gift.Status.DELIVERED) ? Stage.DELIVERED : switch (status) {
            case SHIPPED -> Stage.ON_ITS_WAY;
            case DELIVERED -> Stage.DELIVERED;
            case EXCHANGED -> Stage.EXCHANGED;
            default -> Stage.PREPARING;
        };
        boolean revealed = event.getStatus() == EventStatus.COMPLETED;
        boolean confirmed = gift.map(Gift::getReceivedConfirmedAt).isPresent();
        return new IncomingGift(
                stage,
                confirmed,
                !confirmed && editable(event),
                revealed,
                revealed ? gift.map(Gift::getName).orElse(null) : null,
                revealed ? gift.map(Gift::getDescription).orElse(null) : null,
                event.getGiftExchangeAt());
    }

    /** The recipient confirms they received their gift; a named gift moves to at least DELIVERED. */
    @Transactional
    public IncomingGift confirmReceived(UUID eventId, UUID userId) {
        Event event = events.findById(eventId).orElseThrow(EventAccess::notFound);
        EventAccess.Context context = access.view(event, userId);
        if (!editable(event) || !context.organizationActive() || !isApproved(eventId, userId)) {
            throw new BusinessRuleException("Gift receipt can’t be confirmed at this stage");
        }
        CurrentAssignment assignment = assignments.assignmentOfReceiver(eventId, userId)
                .orElseThrow(() -> new BusinessRuleException("You don’t have a Secret Santa in this event"));
        Gift gift = gifts.findByAssignmentId(assignment.assignmentId()).orElseGet(() -> newGift(event, assignment));
        gift.confirmReceived(Instant.now(clock));
        gifts.save(gift);
        return incoming(eventId, userId);
    }

    // ------------------------------------------------------------------ organizers

    @Transactional(readOnly = true)
    public Progress progress(UUID eventId, UUID organizerId) {
        Event event = events.findById(eventId).orElseThrow(EventAccess::notFound);
        access.organizer(event, organizerId);
        Map<Gift.Status, Long> counts = new EnumMap<>(Gift.Status.class);
        for (Gift.Status s : Gift.Status.values()) {
            counts.put(s, 0L);
        }
        long[] totals = new long[3];
        jdbc.query("""
                select coalesce(g.status, 'NOT_STARTED'), count(*),
                       count(g.received_confirmed_at),
                       count(*) filter (where e.has_budget_limit and g.estimated_price is not null and g.currency = e.currency
                                        and g.estimated_price > e.maximum_budget)
                from matching_assignments a
                join events e on e.id = a.event_id
                left join gifts g on g.assignment_id = a.id
                where a.event_id = ? and a.active
                group by 1
                """, rs -> {
            Gift.Status status = Gift.Status.valueOf(rs.getString(1));
            counts.put(status, rs.getLong(2));
            totals[0] += rs.getLong(2);
            totals[1] += rs.getLong(3);
            totals[2] += rs.getLong(4);
        }, eventId);
        long purchased = counts.entrySet().stream().filter(e -> e.getKey().isAtLeast(Gift.Status.PURCHASED)).mapToLong(Map.Entry::getValue).sum();
        List<StatusCount> byStatus = counts.entrySet().stream().map(e -> new StatusCount(e.getKey(), e.getValue())).toList();
        return new Progress(totals[0], byStatus, purchased, totals[1], totals[2]);
    }

    // ------------------------------------------------------------------ helpers

    private Santa editableSanta(UUID eventId, UUID userId) {
        Event event = events.findById(eventId).orElseThrow(EventAccess::notFound);
        EventAccess.Context context = access.view(event, userId);
        if (!isApproved(eventId, userId) || !VISIBLE.contains(event.getStatus())) {
            throw new BusinessRuleException("You don’t have a recipient in this event");
        }
        CurrentAssignment assignment = assignments.assignmentOfGiver(eventId, userId)
                .orElseThrow(() -> new BusinessRuleException("You don’t have a recipient in this event"));
        Santa santa = new Santa(event, context, assignment);
        String reason = readOnlyReason(santa);
        if (reason != null) {
            throw new BusinessRuleException(reason);
        }
        return santa;
    }

    private Gift giftFor(Santa santa, UUID userId) {
        return gifts.findByAssignmentId(santa.assignment().assignmentId()).orElseGet(() -> newGift(santa.event(), santa.assignment()));
    }

    private Gift newGift(Event event, CurrentAssignment assignment) {
        EventParticipant giver = participants.findByEventIdAndUserId(event.getId(), assignment.giverUserId())
                .orElseThrow(() -> new BusinessRuleException("This assignment is no longer valid"));
        EventParticipant recipient = participants.findByEventIdAndUserId(event.getId(), assignment.receiverUserId())
                .orElseThrow(() -> new BusinessRuleException("This assignment is no longer valid"));
        return new Gift(event.getId(), assignment.assignmentId(), giver.getId(), recipient.getId(), assignment.giverUserId(), Instant.now(clock));
    }

    /** Before the reveal: ACTIVE / REVEAL_PENDING. After it: only if the organizer allows it and it is not archived. */
    private boolean editable(Event event) {
        return EDITABLE.contains(event.getStatus())
                || (event.getStatus() == EventStatus.COMPLETED && reveal.postReveal(event.getId()).giftsWritable());
    }

    private String readOnlyReason(Santa santa) {
        if (!editable(santa.event())) {
            return "This event has finished, so gift tracking is read-only.";
        }
        if (!santa.context().organizationActive()) {
            return "This organization is read-only at the moment.";
        }
        return null;
    }

    private boolean canMarkExchanged(Event event) {
        return event.getStatus() == EventStatus.REVEAL_PENDING
                || event.getStatus() == EventStatus.COMPLETED
                || event.getGiftExchangeAt() == null
                || !Instant.now(clock).isBefore(event.getGiftExchangeAt());
    }

    private boolean isApproved(UUID eventId, UUID userId) {
        return participants.findByEventIdAndUserId(eventId, userId).map(p -> p.getStatus() == ParticipantStatus.APPROVED).orElse(false);
    }

    private static Budget budgetOf(Event event) {
        return new Budget(event.isHasBudgetLimit(), event.getMinimumBudget(), event.getMaximumBudget(), event.getCurrency());
    }

    /** A warning only: the Santa may still save any reasonable price. */
    static BudgetCheck check(Budget budget, BigDecimal price, String currency) {
        if (price == null) {
            return BudgetCheck.NO_PRICE;
        }
        if (!budget.hasLimit()) {
            return BudgetCheck.NO_LIMIT;
        }
        if (budget.currency() != null && !budget.currency().equals(currency)) {
            return BudgetCheck.OTHER_CURRENCY;
        }
        if (budget.maximum() != null && price.compareTo(budget.maximum()) > 0) {
            return BudgetCheck.ABOVE_MAXIMUM;
        }
        if (budget.minimum() != null && price.compareTo(budget.minimum()) < 0) {
            return BudgetCheck.BELOW_MINIMUM;
        }
        return BudgetCheck.WITHIN;
    }

    private static GiftView view(Gift g) {
        return new GiftView(g.getStatus(), g.getWishlistItemId(), g.getName(), g.getDescription(), g.getEstimatedPrice(), g.getCurrency(),
                g.getProductUrl(), g.getPrivateNotes(), g.getStatusChangedAt(), g.getReceivedConfirmedAt(), g.getUpdatedAt());
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
