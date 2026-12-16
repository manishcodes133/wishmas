package com.wishmas.events;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class EventCreationTests extends EventIntegrationTest {

    @Test
    @DisplayName("an owner creates a draft: stored with its creator, slug, budget and a 'created' history row")
    void ownerCreatesDraft() throws Exception {
        Account owner = newAccount();
        UUID org = createPrivateOrg(owner);

        mvc.perform(postAs(owner, events(org), toJson(validEvent())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.slug").value("office-secret-santa"))
                .andExpect(jsonPath("$.organizationId").value(org.toString()))
                .andExpect(jsonPath("$.budget.maximumBudget").value(25))
                .andExpect(jsonPath("$.budget.currency").value("GBP"))
                .andExpect(jsonPath("$.localTimes.registrationOpensAt").value(day(2) + ":00"))
                .andExpect(jsonPath("$.participantCount").value(0))
                .andExpect(jsonPath("$.permissions.canPublish").value(true));

        UUID creator = jdbc.queryForObject("select created_by_user_id from events where organization_id = ?", UUID.class, org);
        assertThat(creator).isEqualTo(owner.id());
        assertThat(jdbc.queryForObject(
                        "select count(*) from event_status_changes c join events e on e.id = c.event_id where e.organization_id = ? and c.to_status = 'DRAFT'",
                        Integer.class, org))
                .isEqualTo(1);
    }

    @Test
    @DisplayName("an admin may create; a member may not, and nothing is stored")
    void adminYesMemberNo() throws Exception {
        Account owner = newAccount();
        Account admin = newAccount();
        Account member = newAccount();
        UUID org = createPrivateOrg(owner);
        addMember(org, admin, "ADMIN");
        addMember(org, member, "MEMBER");

        mvc.perform(postAs(admin, events(org), toJson(validEvent()))).andExpect(status().isCreated());
        mvc.perform(postAs(member, events(org), toJson(with(validEvent(), "name", "Member event")))).andExpect(status().isForbidden());
        assertThat(jdbc.queryForObject("select count(*) from events where organization_id = ?", Integer.class, org)).isEqualTo(1);
    }

    @Test
    @DisplayName("unknown, foreign and suspended organizations cannot receive events")
    void organizationChecks() throws Exception {
        Account owner = newAccount();
        Account stranger = newAccount();
        UUID org = createPrivateOrg(owner);

        mvc.perform(postAs(owner, events(UUID.randomUUID()), toJson(validEvent()))).andExpect(status().isNotFound());
        mvc.perform(postAs(stranger, events(org), toJson(validEvent()))).andExpect(status().isNotFound());

        setOrganizationStatus(org, "SUSPENDED");
        mvc.perform(postAs(owner, events(org), toJson(validEvent()))).andExpect(status().isUnprocessableEntity());
        assertThat(jdbc.queryForObject("select count(*) from events where organization_id = ?", Integer.class, org)).isZero();
    }

    @Test
    @DisplayName("date order is enforced with one clear error per field")
    void invalidDates() throws Exception {
        Account owner = newAccount();
        UUID org = createPrivateOrg(owner);

        mvc.perform(postAs(owner, events(org), toJson(with(validEvent(), "registrationClosesAt", day(1)))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", hasItem("registrationClosesAt")));
        mvc.perform(postAs(owner, events(org), toJson(with(validEvent(), "matchingScheduledAt", day(5)))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", hasItem("matchingScheduledAt")));
        mvc.perform(postAs(owner, events(org), toJson(with(validEvent(), "giftPurchaseDeadline", day(25)))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", hasItem("giftPurchaseDeadline")));
        mvc.perform(postAs(owner, events(org), toJson(with(validEvent(), "revealScheduledAt", day(19)))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", hasItem("revealScheduledAt")));
        mvc.perform(postAs(owner, events(org), toJson(with(validEvent(), "timeZone", "Mars/Olympus"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", hasItem("timeZone")));
        assertThat(jdbc.queryForObject("select count(*) from events where organization_id = ?", Integer.class, org)).isZero();
    }

    @Test
    @DisplayName("dates are interpreted in the event's time zone, and a time inside a DST gap is rejected")
    void timeZones() throws Exception {
        Account owner = newAccount();
        UUID org = createPrivateOrg(owner);
        UUID tokyo = createEvent(owner, org, with(validEvent(), "name", "Tokyo party", "timeZone", "Asia/Tokyo"));
        LocalDateTime opens = LocalDateTime.parse(day(2));
        java.time.Instant stored = jdbc.queryForObject("select registration_opens_at from events where id = ?", java.sql.Timestamp.class, tokyo).toInstant();
        assertThat(stored).isEqualTo(opens.atZone(ZoneId.of("Asia/Tokyo")).toInstant());

        // 01:30 on the last Sunday of March does not exist in London (clocks jump 01:00 → 02:00).
        int year = LocalDateTime.now().getYear() + 1;
        LocalDateTime lastSunday = LocalDateTime.of(year, 3, 31, 1, 30);
        while (lastSunday.getDayOfWeek() != java.time.DayOfWeek.SUNDAY) lastSunday = lastSunday.minusDays(1);
        mvc.perform(postAs(owner, events(org), toJson(with(validEvent(), "name", "Gap", "revealScheduledAt", lastSunday.toString()))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("revealScheduledAt"));
    }

    @Test
    @DisplayName("budget rules: min ≤ max, non-negative, known currency; no budget clears the values")
    void budgets() throws Exception {
        Account owner = newAccount();
        UUID org = createPrivateOrg(owner);

        mvc.perform(postAs(owner, events(org), toJson(with(validEvent(), "minimumBudget", 50)))).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", hasItem("minimumBudget")));
        mvc.perform(postAs(owner, events(org), toJson(with(validEvent(), "minimumBudget", -1)))).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", hasItem("minimumBudget")));
        mvc.perform(postAs(owner, events(org), toJson(with(validEvent(), "currency", "XYZ")))).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", hasItem("currency")));
        mvc.perform(postAs(owner, events(org), toJson(with(validEvent(), "maximumBudget", null)))).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", hasItem("maximumBudget")));

        UUID noBudget = createEvent(owner, org, with(validEvent(), "hasBudgetLimit", false));
        assertThat(jdbc.queryForObject("select maximum_budget is null and currency is null from events where id = ?", Boolean.class, noBudget)).isTrue();
    }

    @Test
    @DisplayName("participant limits must be positive and not below the minimum")
    void participants() throws Exception {
        Account owner = newAccount();
        UUID org = createPrivateOrg(owner);
        mvc.perform(postAs(owner, events(org), toJson(with(validEvent(), "participantLimit", 0)))).andExpect(status().isBadRequest());
        mvc.perform(postAs(owner, events(org), toJson(with(validEvent(), "minimumParticipants", 1)))).andExpect(status().isBadRequest());
        mvc.perform(postAs(owner, events(org), toJson(with(validEvent(), "participantLimit", 4, "minimumParticipants", 5))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", hasItem("participantLimit")));
    }

    @Test
    @DisplayName("slugs are unique per organization; the same name in another organization keeps the plain slug")
    void slugs() throws Exception {
        Account owner = newAccount();
        UUID org = createPrivateOrg(owner);
        UUID other = createPrivateOrg(owner);
        createEvent(owner, org, validEvent());
        mvc.perform(postAs(owner, events(org), toJson(validEvent())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.slug").value(startsWith("office-secret-santa-")));
        mvc.perform(postAs(owner, events(other), toJson(validEvent())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.slug").value("office-secret-santa"));
    }

    @Test
    @DisplayName("create-and-publish publishes in one step, or saves nothing if the event is not ready")
    void createAndPublish() throws Exception {
        Account owner = newAccount();
        UUID org = createPrivateOrg(owner);
        mvc.perform(postAs(owner, events(org), toJson(with(validEvent(), "publish", true))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("UPCOMING"))
                .andExpect(jsonPath("$.publishedAt").exists());

        mvc.perform(postAs(owner, events(org), toJson(with(validEvent(), "name", "Not ready", "giftExchangeAt", null, "revealScheduledAt", null, "publish", true))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", hasItem("giftExchangeAt")));
        assertThat(jdbc.queryForObject("select count(*) from events where organization_id = ?", Integer.class, org)).isEqualTo(1);
    }

    @Test
    @DisplayName("unsafe text and non-https cover images are rejected")
    void inputHygiene() throws Exception {
        Account owner = newAccount();
        UUID org = createPrivateOrg(owner);
        mvc.perform(postAs(owner, events(org), toJson(with(validEvent(), "name", "<script>x</script>")))).andExpect(status().isBadRequest());
        mvc.perform(postAs(owner, events(org), toJson(with(validEvent(), "coverImageUrl", "javascript:alert(1)")))).andExpect(status().isBadRequest());
        mvc.perform(postAs(owner, events(org), toJson(with(validEvent(), "eventType", "RAFFLE")))).andExpect(status().isBadRequest());
    }
}
