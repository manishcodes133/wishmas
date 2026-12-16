package com.wishmas.events;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.wishmas.organizations.OrganizationIntegrationTest;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MvcResult;

/** Shared helpers for the event tests. Dates are built relative to "now" so the tests never go stale. */
public abstract class EventIntegrationTest extends OrganizationIntegrationTest {

    public static final String ZONE = "Europe/London";

    @Autowired
    public EventScheduler scheduler;

    /** A local date-time {@code days} from now in {@link #ZONE}, at 10:00 (never inside a DST gap). */
    public static String day(int days) {
        return LocalDateTime.now(ZoneId.of(ZONE)).truncatedTo(ChronoUnit.DAYS).plusDays(days).withHour(10).toString();
    }

    /** A complete, publishable configuration. Override entries to vary it. */
    public static Map<String, Object> validEvent() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("name", "Office Secret Santa");
        body.put("description", "Our yearly gift swap");
        body.put("eventType", "SECRET_SANTA");
        body.put("timeZone", ZONE);
        body.put("hasBudgetLimit", true);
        body.put("minimumBudget", 10);
        body.put("maximumBudget", 25);
        body.put("currency", "GBP");
        body.put("registrationOpensAt", day(2));
        body.put("registrationClosesAt", day(10));
        body.put("participantLimit", 30);
        body.put("minimumParticipants", 3);
        body.put("matchingScheduledAt", day(11));
        body.put("giftPurchaseDeadline", day(18));
        body.put("giftExchangeAt", day(20));
        body.put("revealScheduledAt", day(20));
        return body;
    }

    public static Map<String, Object> with(Map<String, Object> body, Object... pairs) {
        Map<String, Object> copy = new LinkedHashMap<>(body);
        for (int i = 0; i < pairs.length; i += 2) {
            copy.put((String) pairs[i], pairs[i + 1]);
        }
        return copy;
    }

    /** Minimal JSON writer for flat maps of strings, numbers, booleans and nulls. */
    public static String toJson(Map<String, Object> body) {
        StringBuilder out = new StringBuilder("{");
        body.forEach((key, value) -> {
            if (out.length() > 1) out.append(',');
            out.append('"').append(key).append("\":");
            if (value == null || value instanceof Number || value instanceof Boolean) {
                out.append(value);
            } else {
                out.append('"').append(value.toString().replace("\\", "\\\\").replace("\"", "\\\"")).append('"');
            }
        });
        return out.append('}').toString();
    }

    public static String events(UUID organizationId) {
        return "/api/v1/organizations/" + organizationId + "/events";
    }

    public static String event(UUID eventId) {
        return "/api/v1/events/" + eventId;
    }

    public UUID createEvent(Account organizer, UUID organizationId, Map<String, Object> body) throws Exception {
        MvcResult result = mvc.perform(postAs(organizer, events(organizationId), toJson(body))).andExpect(status().isCreated()).andReturn();
        return UUID.fromString(JsonPath.read(result.getResponse().getContentAsString(), "$.id"));
    }

    public UUID createPublished(Account organizer, UUID organizationId) throws Exception {
        return createEvent(organizer, organizationId, with(validEvent(), "publish", true));
    }

    public String eventStatus(UUID eventId) {
        return jdbc.queryForObject("select status from events where id = ?", String.class, eventId);
    }

    public int historyCount(UUID eventId) {
        return jdbc.queryForObject("select count(*) from event_status_changes where event_id = ?", Integer.class, eventId);
    }

    /** Moves the registration window into the past/present directly, as time passing would. */
    public void shiftRegistration(UUID eventId, String opensSql, String closesSql) {
        jdbc.update("update events set registration_opens_at = " + opensSql + ", registration_closes_at = " + closesSql + " where id = ?", eventId);
    }

    public void setOrganizationStatus(UUID organizationId, String status) {
        jdbc.update("update organizations set status = ? where id = ?", status, organizationId);
    }
}
