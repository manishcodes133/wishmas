package com.wishmas.wishlists;

import com.wishmas.common.api.ApiError.FieldViolation;
import com.wishmas.common.exception.ApiException;
import com.wishmas.common.exception.BusinessRuleException;
import com.wishmas.common.exception.ConflictException;
import com.wishmas.common.exception.ErrorCode;
import com.wishmas.common.exception.FieldValidationException;
import com.wishmas.common.exception.ResourceNotFoundException;
import com.wishmas.events.Currencies;
import com.wishmas.events.Event;
import com.wishmas.events.EventAccess;
import com.wishmas.events.EventRepository;
import com.wishmas.participants.EventParticipant;
import com.wishmas.participants.EventParticipantRepository;
import com.wishmas.participants.ParticipantStatus;
import com.wishmas.users.User;
import com.wishmas.users.UserRepository;
import com.wishmas.wishlists.WishlistDtos.EventWishlistStatus;
import com.wishmas.wishlists.WishlistDtos.ItemRequest;
import com.wishmas.wishlists.WishlistDtos.ItemView;
import com.wishmas.wishlists.WishlistDtos.MyWishlist;
import com.wishmas.wishlists.WishlistDtos.ParticipantWishlistStatus;
import com.wishmas.wishlists.WishlistDtos.WishlistRequest;
import com.wishmas.wishlists.WishlistDtos.WishlistView;
import java.net.URI;
import java.net.URISyntaxException;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The owner's side of wishlists. Every call checks that the caller is a confirmed participant of the
 * event (through the event's organization) and owns the wishlist. Contents are never returned to
 * anyone else here; the assigned Secret Santa reads them through {@link RecipientWishlistService}.
 *
 * <p>Editing is possible while the participant is confirmed, the event has not ended, the gift
 * purchase deadline has not passed and, from matching on, only if the event allows wishlist updates
 * after matching. A completed wishlist is locked until its owner reopens it.
 */
@Service
public class WishlistService {

    static final int MAX_ITEMS = 50;

    private final EventRepository events;
    private final EventAccess access;
    private final EventParticipantRepository participants;
    private final EventWishlistRepository wishlists;
    private final WishlistItemRepository items;
    private final UserRepository users;
    private final Clock clock;

    WishlistService(
            EventRepository events,
            EventAccess access,
            EventParticipantRepository participants,
            EventWishlistRepository wishlists,
            WishlistItemRepository items,
            UserRepository users,
            Clock clock) {
        this.events = events;
        this.access = access;
        this.participants = participants;
        this.wishlists = wishlists;
        this.items = items;
        this.users = users;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public MyWishlist mine(UUID eventId, UUID userId) {
        Event event = visibleEvent(eventId, userId);
        EventParticipant participant = participants.findByEventIdAndUserId(eventId, userId).orElse(null);
        String blocked = editBlockedReason(event, participant);
        EventWishlist wishlist = wishlists.findByEventIdAndUserId(eventId, userId).orElse(null);
        return new MyWishlist(
                wishlist == null ? null : view(wishlist, event, participant, true),
                wishlist == null && blocked == null,
                blocked,
                event.getCurrency());
    }

    @Transactional
    public WishlistView create(UUID eventId, UUID userId, WishlistRequest request) {
        Event event = visibleEvent(eventId, userId);
        EventParticipant participant = editableParticipant(event, userId);
        if (wishlists.findByEventIdAndUserId(eventId, userId).isPresent()) {
            throw new ConflictException("You already have a wishlist for this event");
        }
        EventWishlist wishlist = new EventWishlist(eventId, participant.getId(), userId);
        apply(wishlist, request);
        wishlists.saveAndFlush(wishlist);
        return view(wishlist, event, participant, true);
    }

    @Transactional
    public WishlistView update(UUID eventId, UUID userId, WishlistRequest request) {
        Event event = visibleEvent(eventId, userId);
        EventParticipant participant = editableParticipant(event, userId);
        EventWishlist wishlist = wishlists.findByEventIdAndUserId(eventId, userId).orElseThrow(() -> new ResourceNotFoundException("Wishlist"));
        requireOpen(wishlist);
        apply(wishlist, request);
        wishlists.saveAndFlush(wishlist);
        return view(wishlist, event, participant, true);
    }

    @Transactional
    public WishlistView addItem(UUID eventId, UUID userId, ItemRequest request) {
        Event event = visibleEvent(eventId, userId);
        EventParticipant participant = editableParticipant(event, userId);
        EventWishlist wishlist = wishlists.findByEventIdAndUserId(eventId, userId)
                .orElseThrow(() -> new BusinessRuleException("Create your wishlist first"));
        requireOpen(wishlist);
        List<WishlistItem> current = items.findVisible(wishlist.getId());
        if (current.size() >= MAX_ITEMS) {
            throw new BusinessRuleException("A wishlist can hold up to " + MAX_ITEMS + " items");
        }
        int position = current.stream().mapToInt(WishlistItem::getPosition).max().orElse(-1) + 1;
        WishlistItem item = new WishlistItem(wishlist.getId(), position);
        applyItem(item, request, event, false);
        items.saveAndFlush(item);
        touch(wishlist);
        return view(wishlist, event, participant, true);
    }

    @Transactional
    public WishlistView updateItem(UUID wishlistId, UUID itemId, UUID userId, ItemRequest request) {
        Owned owned = owned(wishlistId, userId);
        requireOpen(owned.wishlist());
        WishlistItem item = items.findByIdAndWishlistId(itemId, wishlistId)
                .filter(i -> i.getStatus() != WishlistItem.Status.REMOVED)
                .orElseThrow(() -> new ResourceNotFoundException("Wishlist item"));
        applyItem(item, request, owned.event(), true);
        items.saveAndFlush(item);
        touch(owned.wishlist());
        return view(owned.wishlist(), owned.event(), owned.participant(), true);
    }

    @Transactional
    public WishlistView deleteItem(UUID wishlistId, UUID itemId, UUID userId) {
        Owned owned = owned(wishlistId, userId);
        requireOpen(owned.wishlist());
        WishlistItem item = items.findByIdAndWishlistId(itemId, wishlistId)
                .filter(i -> i.getStatus() != WishlistItem.Status.REMOVED)
                .orElseThrow(() -> new ResourceNotFoundException("Wishlist item"));
        item.markRemoved();
        items.saveAndFlush(item);
        touch(owned.wishlist());
        return view(owned.wishlist(), owned.event(), owned.participant(), true);
    }

    /** {@code itemIds} must list every visible item exactly once, in the new order. */
    @Transactional
    public WishlistView reorder(UUID wishlistId, UUID userId, List<UUID> itemIds) {
        Owned owned = owned(wishlistId, userId);
        requireOpen(owned.wishlist());
        List<WishlistItem> current = items.findVisible(wishlistId);
        Map<UUID, WishlistItem> byId = current.stream().collect(Collectors.toMap(WishlistItem::getId, Function.identity()));
        if (itemIds.size() != current.size() || !byId.keySet().equals(new HashSet<>(itemIds))) {
            throw new FieldValidationException("itemIds", "must list every item of the wishlist exactly once");
        }
        for (int i = 0; i < itemIds.size(); i++) {
            byId.get(itemIds.get(i)).setPosition(i);
        }
        items.saveAllAndFlush(current);
        touch(owned.wishlist());
        return view(owned.wishlist(), owned.event(), owned.participant(), true);
    }

    @Transactional
    public WishlistView complete(UUID wishlistId, UUID userId) {
        Owned owned = owned(wishlistId, userId);
        if (owned.wishlist().getCompletedAt() == null) {
            if (items.findVisible(wishlistId).isEmpty()) {
                throw new BusinessRuleException("Add at least one item before marking your wishlist complete");
            }
            owned.wishlist().setCompletedAt(Instant.now(clock));
            wishlists.saveAndFlush(owned.wishlist());
        }
        return view(owned.wishlist(), owned.event(), owned.participant(), true);
    }

    @Transactional
    public WishlistView reopen(UUID wishlistId, UUID userId) {
        Owned owned = owned(wishlistId, userId);
        if (owned.wishlist().getCompletedAt() != null) {
            owned.wishlist().setCompletedAt(null);
            wishlists.saveAndFlush(owned.wishlist());
        }
        return view(owned.wishlist(), owned.event(), owned.participant(), true);
    }

    /** Organizers: completion per confirmed participant. Contents only when the owner shared them with organizers. */
    @Transactional(readOnly = true)
    public EventWishlistStatus status(UUID eventId, UUID organizerId) {
        Event event = events.findById(eventId).orElseThrow(EventAccess::notFound);
        access.organizer(event, organizerId);
        List<EventParticipant> confirmed = participants.findByEventIdAndStatus(eventId, ParticipantStatus.APPROVED);
        Map<UUID, EventWishlist> byParticipant = wishlists.findByEventId(eventId).stream()
                .collect(Collectors.toMap(EventWishlist::getParticipantId, Function.identity()));
        List<UUID> wishlistIds = byParticipant.values().stream().map(EventWishlist::getId).toList();
        Map<UUID, Integer> counts = new HashMap<>();
        if (!wishlistIds.isEmpty()) {
            for (Object[] row : items.countVisible(wishlistIds)) {
                counts.put((UUID) row[0], ((Long) row[1]).intValue());
            }
        }
        Map<UUID, String> names = users.findAllById(confirmed.stream().map(EventParticipant::getUserId).toList()).stream()
                .collect(Collectors.toMap(User::getId, WishlistService::nameOf));
        List<ParticipantWishlistStatus> entries = new ArrayList<>();
        int with = 0;
        int done = 0;
        for (EventParticipant p : confirmed) {
            EventWishlist w = byParticipant.get(p.getId());
            boolean completed = w != null && w.getCompletedAt() != null;
            with += w == null ? 0 : 1;
            done += completed ? 1 : 0;
            entries.add(new ParticipantWishlistStatus(
                    p.getId(),
                    names.getOrDefault(p.getUserId(), "A member"),
                    w != null,
                    w == null ? 0 : counts.getOrDefault(w.getId(), 0),
                    completed,
                    w != null && w.getVisibility() == EventWishlist.Visibility.SANTA_AND_ORGANIZERS ? w.getId() : null));
        }
        entries.sort((a, b) -> a.name().compareToIgnoreCase(b.name()));
        return new EventWishlistStatus(confirmed.size(), with, done, entries);
    }

    /** Organizers may read a wishlist only when its owner chose to share it with organizers. */
    @Transactional(readOnly = true)
    public WishlistView sharedWithOrganizers(UUID eventId, UUID wishlistId, UUID organizerId) {
        Event event = events.findById(eventId).orElseThrow(EventAccess::notFound);
        access.organizer(event, organizerId);
        EventWishlist wishlist = wishlists.findById(wishlistId)
                .filter(w -> w.getEventId().equals(eventId))
                .filter(w -> w.getVisibility() == EventWishlist.Visibility.SANTA_AND_ORGANIZERS)
                .orElseThrow(() -> new ResourceNotFoundException("Wishlist"));
        return view(wishlist, event, null, false);
    }

    // ------------------------------------------------------------------ rules and helpers

    private record Owned(EventWishlist wishlist, Event event, EventParticipant participant) {}

    /** Loads a wishlist the caller owns and may edit. Anyone else gets 404: wishlist ids reveal nothing. */
    private Owned owned(UUID wishlistId, UUID userId) {
        EventWishlist wishlist = wishlists.findById(wishlistId)
                .filter(w -> w.getUserId().equals(userId))
                .orElseThrow(() -> new ResourceNotFoundException("Wishlist"));
        Event event = visibleEvent(wishlist.getEventId(), userId);
        EventParticipant participant = editableParticipant(event, userId);
        return new Owned(wishlist, event, participant);
    }

    private Event visibleEvent(UUID eventId, UUID userId) {
        Event event = events.findById(eventId).orElseThrow(EventAccess::notFound);
        access.view(event, userId);
        return event;
    }

    private EventParticipant editableParticipant(Event event, UUID userId) {
        EventParticipant participant = participants.findByEventIdAndUserId(event.getId(), userId).orElse(null);
        String blocked = editBlockedReason(event, participant);
        if (blocked != null) {
            if (participant == null || participant.getStatus() != ParticipantStatus.APPROVED) {
                throw new ApiException(ErrorCode.ACCESS_DENIED, blocked);
            }
            throw new BusinessRuleException(blocked);
        }
        return participant;
    }

    private String editBlockedReason(Event event, EventParticipant participant) {
        if (participant == null || participant.getStatus() != ParticipantStatus.APPROVED) {
            return "Only confirmed participants have a wishlist for this event";
        }
        if (event.getStatus().isTerminal()) {
            return "This event has ended";
        }
        if (event.getStatus().isMatchingOrLater() && !event.isAllowWishlistUpdatesAfterMatching()) {
            return "Wishlists are locked now that matching has started";
        }
        Instant deadline = event.getGiftPurchaseDeadline();
        if (deadline != null && !Instant.now(clock).isBefore(deadline)) {
            return "The gift purchase deadline has passed";
        }
        return null;
    }

    private static void requireOpen(EventWishlist wishlist) {
        if (wishlist.getCompletedAt() != null) {
            throw new ConflictException("Your wishlist is marked complete. Reopen it to make changes");
        }
    }

    private void touch(EventWishlist wishlist) {
        // Bumps updated_at/version so the owner and their Santa see the latest edit time.
        wishlists.saveAndFlush(wishlist);
    }

    private static void apply(EventWishlist wishlist, WishlistRequest r) {
        wishlist.update(
                r.title().trim(), blankToNull(r.introduction()), blankToNull(r.preferences()), blankToNull(r.clothingSize()),
                blankToNull(r.giftNotes()), r.visibility() == null ? EventWishlist.Visibility.SANTA_ONLY : r.visibility());
    }

    private static void applyItem(WishlistItem item, ItemRequest r, Event event, boolean existing) {
        List<FieldViolation> errors = new ArrayList<>();
        String productUrl = checkedUrl("productUrl", r.productUrl(), false, errors);
        String imageUrl = checkedUrl("imageUrl", r.imageUrl(), true, errors);
        String currency = null;
        if (r.estimatedPrice() != null) {
            currency = r.currency() != null ? r.currency() : event.getCurrency();
            if (currency == null) {
                errors.add(new FieldViolation("currency", "Choose a currency for the price"));
            } else if (!Currencies.SUPPORTED.contains(currency)) {
                errors.add(new FieldViolation("currency", "This currency is not supported"));
            }
        }
        WishlistItem.Status status = r.status() == null ? (existing ? item.getStatus() : WishlistItem.Status.ACTIVE) : r.status();
        if (status == WishlistItem.Status.REMOVED) {
            errors.add(new FieldViolation("status", "Use delete to remove an item"));
        }
        if (!errors.isEmpty()) {
            throw new FieldValidationException(errors);
        }
        item.update(
                r.productName().trim(), blankToNull(r.description()), productUrl, imageUrl, r.estimatedPrice(), currency,
                blankToNull(r.category()), r.priority() == null ? WishlistItem.Priority.MEDIUM : r.priority(), blankToNull(r.notes()), status);
    }

    /**
     * Product links may be http(s) to any public host (Amazon, Flipkart, Myntra, ...); images must be
     * https. No other scheme (javascript:, data:, file:), no embedded credentials, no whitespace.
     */
    public static String checkedUrl(String field, String value, boolean httpsOnly, List<FieldViolation> errors) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String url = value.trim();
        try {
            URI uri = new URI(url);
            String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
            boolean schemeOk = httpsOnly ? scheme.equals("https") : scheme.equals("https") || scheme.equals("http");
            if (!schemeOk || uri.getHost() == null || !uri.getHost().contains(".") || uri.getRawUserInfo() != null || url.chars().anyMatch(Character::isWhitespace)) {
                errors.add(new FieldViolation(field, httpsOnly ? "Enter a valid https:// image link" : "Enter a valid web link starting with https:// or http://"));
                return null;
            }
            return url;
        } catch (URISyntaxException ex) {
            errors.add(new FieldViolation(field, "Enter a valid web link"));
            return null;
        }
    }

    WishlistView view(EventWishlist wishlist, Event event, EventParticipant participant, boolean owner) {
        String blocked = owner ? editBlockedReason(event, participant) : "Read only";
        List<ItemView> list = items.findVisible(wishlist.getId()).stream().map(WishlistService::itemView).toList();
        return new WishlistView(
                wishlist.getId(), wishlist.getEventId(), wishlist.getTitle(), wishlist.getIntroduction(), wishlist.getPreferences(),
                wishlist.getClothingSize(), wishlist.getGiftNotes(), wishlist.getVisibility(), wishlist.getCompletedAt() != null,
                wishlist.getCompletedAt(), list, owner && blocked == null, owner ? blocked : null, MAX_ITEMS, wishlist.getUpdatedAt());
    }

    static ItemView itemView(WishlistItem i) {
        return new ItemView(
                i.getId(), i.getProductName(), i.getDescription(), i.getProductUrl(), i.getImageUrl(), i.getEstimatedPrice(),
                i.getCurrency(), i.getCategory(), i.getPriority(), i.getNotes(), i.getPosition(), i.getStatus());
    }

    static String nameOf(User user) {
        return user.getDisplayName() != null && !user.getDisplayName().isBlank() ? user.getDisplayName() : user.getFullName();
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
