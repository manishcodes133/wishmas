package com.wishmas.events;

import com.wishmas.common.api.ApiError.FieldViolation;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Server-side validation of an event's configuration. Dates are interpreted in the event's own time
 * zone, then compared as instants, so the rules hold regardless of the organizer's or server's zone.
 */
final class EventRules {

    private EventRules() {}

    /** The request's local date-times converted to instants in its time zone. */
    record Times(ZoneId zone, Instant opensAt, Instant closesAt, Instant matchingAt, Instant purchaseDeadline, Instant exchangeAt, Instant revealAt) {}

    static Times resolve(EventRequest r, List<FieldViolation> errors) {
        ZoneId zone;
        try {
            zone = ZoneId.of(r.timeZone());
        } catch (DateTimeException | NullPointerException ex) {
            errors.add(new FieldViolation("timeZone", "Choose a valid time zone"));
            zone = ZoneId.of("UTC");
        }
        return new Times(
                zone,
                toInstant("registrationOpensAt", r.registrationOpensAt(), zone, errors),
                toInstant("registrationClosesAt", r.registrationClosesAt(), zone, errors),
                toInstant("matchingScheduledAt", r.matchingScheduledAt(), zone, errors),
                toInstant("giftPurchaseDeadline", r.giftPurchaseDeadline(), zone, errors),
                toInstant("giftExchangeAt", r.giftExchangeAt(), zone, errors),
                toInstant("revealScheduledAt", r.revealScheduledAt(), zone, errors));
    }

    /**
     * Strict conversion: a local time inside a daylight-saving gap (e.g. 02:30 on the night clocks go
     * forward) does not exist in that zone and is rejected rather than silently shifted.
     */
    static Instant toInstant(String field, LocalDateTime local, ZoneId zone, List<FieldViolation> errors) {
        if (local == null) {
            return null;
        }
        ZonedDateTime zoned = local.atZone(zone);
        if (!zoned.toLocalDateTime().equals(local)) {
            errors.add(new FieldViolation(field, "This time does not exist in " + zone.getId() + " (clocks change then). Pick another time"));
            return null;
        }
        return zoned.toInstant();
    }

    static LocalDateTime toLocal(Instant instant, String zone) {
        return instant == null ? null : LocalDateTime.ofInstant(instant, ZoneId.of(zone));
    }

    /** Budget, participant and date-order rules. Adds every problem, so the form can show them all at once. */
    static void validate(EventRequest r, Times t, List<FieldViolation> errors) {
        if (EventRequest.flag(r.hasBudgetLimit(), false)) {
            if (r.maximumBudget() == null) {
                errors.add(new FieldViolation("maximumBudget", "Enter the maximum budget"));
            }
            if (r.currency() == null || r.currency().isBlank()) {
                errors.add(new FieldViolation("currency", "Choose a currency"));
            } else if (!Currencies.SUPPORTED.contains(r.currency())) {
                errors.add(new FieldViolation("currency", "This currency is not supported"));
            }
            if (r.minimumBudget() != null && r.maximumBudget() != null && r.minimumBudget().compareTo(r.maximumBudget()) > 0) {
                errors.add(new FieldViolation("minimumBudget", "The minimum budget cannot be more than the maximum"));
            }
        }

        int minimum = r.minimumParticipants() == null ? 3 : r.minimumParticipants();
        if (r.participantLimit() != null && r.participantLimit() < minimum) {
            errors.add(new FieldViolation("participantLimit", "The participant limit must be at least the minimum number of participants (" + minimum + ")"));
        }

        after(errors, "registrationClosesAt", t.closesAt(), t.opensAt(), false, "Registration must close after it opens");
        after(errors, "matchingScheduledAt", t.matchingAt(), t.closesAt(), true, "Matching must happen on or after registration closes");
        after(errors, "giftPurchaseDeadline", t.purchaseDeadline(), t.matchingAt(), true, "The gift purchase deadline must be on or after matching");
        after(errors, "giftPurchaseDeadline", t.exchangeAt(), t.purchaseDeadline(), true, "The gift purchase deadline must be on or before the gift exchange");
        after(errors, "giftExchangeAt", t.exchangeAt(), t.closesAt(), false, "The gift exchange must be after registration closes");
        after(errors, "giftExchangeAt", t.exchangeAt(), t.matchingAt(), true, "The gift exchange must be on or after matching");
        after(errors, "revealScheduledAt", t.revealAt(), t.exchangeAt(), true, "The reveal must be on or after the gift exchange");
        after(errors, "revealScheduledAt", t.revealAt(), t.matchingAt(), false, "The reveal must be after matching");
    }

    /** Adds {@code message} under {@code field} unless {@code later} is after (or, when allowed, equal to) {@code earlier}. */
    private static void after(List<FieldViolation> errors, String field, Instant later, Instant earlier, boolean equalAllowed, String message) {
        if (later == null || earlier == null) {
            return;
        }
        boolean ok = equalAllowed ? !later.isBefore(earlier) : later.isAfter(earlier);
        if (!ok && errors.stream().noneMatch(e -> e.field().equals(field))) {
            errors.add(new FieldViolation(field, message));
        }
    }

    /** What must be true before an event can be published. Empty means "ready". */
    static List<FieldViolation> publishIssues(Event e, Instant now) {
        List<FieldViolation> issues = new ArrayList<>();
        if (e.getRegistrationOpensAt() == null) {
            issues.add(new FieldViolation("registrationOpensAt", "Set when registration opens"));
        }
        if (e.getRegistrationClosesAt() == null) {
            issues.add(new FieldViolation("registrationClosesAt", "Set when registration closes"));
        } else if (!e.getRegistrationClosesAt().isAfter(now)) {
            issues.add(new FieldViolation("registrationClosesAt", "Registration must close in the future"));
        }
        if (e.getGiftExchangeAt() == null) {
            issues.add(new FieldViolation("giftExchangeAt", "Set the gift exchange date"));
        } else if (!e.getGiftExchangeAt().isAfter(now)) {
            issues.add(new FieldViolation("giftExchangeAt", "The gift exchange must be in the future"));
        }
        return issues;
    }
}
