package com.wishmas.events;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class EventUpdateTests extends EventIntegrationTest {

    @Test
    @DisplayName("organizers update the configuration; the slug, creator and status stay as they were")
    void permittedUpdate() throws Exception {
        Account owner = newAccount();
        Account admin = newAccount();
        UUID org = createPrivateOrg(owner);
        addMember(org, admin, "ADMIN");
        UUID id = createEvent(owner, org, validEvent());

        mvc.perform(putAs(admin, event(id), toJson(with(validEvent(),
                        "name", "Renamed party", "maximumBudget", 40, "eventType", "GIFT_EXCHANGE",
                        "status", "COMPLETED", "slug", "hijack", "organizationId", UUID.randomUUID().toString(), "createdBy", "x"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Renamed party"))
                .andExpect(jsonPath("$.eventType").value("GIFT_EXCHANGE"))
                .andExpect(jsonPath("$.budget.maximumBudget").value(40))
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.slug").value("office-secret-santa"))
                .andExpect(jsonPath("$.organizationId").value(org.toString()));
        assertThat(jdbc.queryForObject("select created_by_user_id from events where id = ?", UUID.class, id)).isEqualTo(owner.id());
    }

    @Test
    @DisplayName("members and outsiders cannot update, including through another organization's context")
    void unauthorized() throws Exception {
        Account owner = newAccount();
        Account member = newAccount();
        Account otherOwner = newAccount();
        UUID org = createPrivateOrg(owner);
        createPrivateOrg(otherOwner);
        addMember(org, member, "MEMBER");
        UUID id = createPublished(owner, org);

        mvc.perform(putAs(member, event(id), toJson(with(validEvent(), "name", "Mine now")))).andExpect(status().isForbidden());
        mvc.perform(putAs(otherOwner, event(id), toJson(with(validEvent(), "name", "Mine now")))).andExpect(status().isNotFound());
        assertThat(jdbc.queryForObject("select name from events where id = ?", String.class, id)).isEqualTo("Office Secret Santa");
    }

    @Test
    @DisplayName("after publishing the type is fixed; after opening, the opening time and time zone are fixed")
    void lockedFields() throws Exception {
        Account owner = newAccount();
        UUID org = createPrivateOrg(owner);
        UUID id = createPublished(owner, org);

        mvc.perform(putAs(owner, event(id), toJson(with(validEvent(), "eventType", "CUSTOM"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", hasItem("eventType")));

        mvc.perform(postAs(owner, event(id) + "/registration/open?override=true", "")).andExpect(status().isOk());
        mvc.perform(putAs(owner, event(id), toJson(with(validEvent(), "registrationOpensAt", day(3)))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", hasItem("registrationOpensAt")));
        mvc.perform(putAs(owner, event(id), toJson(with(validEvent(), "timeZone", "Europe/Paris"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", hasItem("timeZone")));
        // Extending registration while open is fine.
        mvc.perform(putAs(owner, event(id), toJson(with(validEvent(), "registrationClosesAt", day(11), "matchingScheduledAt", day(12)))))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("a published event cannot lose its required dates or get a past opening time")
    void publishedDates() throws Exception {
        Account owner = newAccount();
        UUID org = createPrivateOrg(owner);
        UUID id = createPublished(owner, org);
        mvc.perform(putAs(owner, event(id), toJson(with(validEvent(), "giftExchangeAt", null, "revealScheduledAt", null))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", hasItem("giftExchangeAt")));
        mvc.perform(putAs(owner, event(id), toJson(with(validEvent(), "registrationOpensAt", day(-1)))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", hasItem("registrationOpensAt")));
    }

    @Test
    @DisplayName("from matching on only descriptive texts change; cancelled and completed events are frozen")
    void lateAndTerminal() throws Exception {
        Account owner = newAccount();
        UUID org = createPrivateOrg(owner);
        UUID matching = createPublished(owner, org);
        jdbc.update("update events set status = 'MATCHING' where id = ?", matching);
        mvc.perform(putAs(owner, event(matching), toJson(with(validEvent(), "name", "Still editable", "description", "New words"))))
                .andExpect(status().isOk());
        mvc.perform(putAs(owner, event(matching), toJson(with(validEvent(), "maximumBudget", 99))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", hasItem("maximumBudget")));

        UUID cancelled = createEvent(owner, org, with(validEvent(), "name", "Cancelled one"));
        mvc.perform(postAs(owner, event(cancelled) + "/cancel", "{\"reason\":\"Venue fell through\"}")).andExpect(status().isOk());
        mvc.perform(putAs(owner, event(cancelled), toJson(with(validEvent(), "name", "Back from the dead"))))
                .andExpect(status().isUnprocessableEntity());
        assertThat(eventStatus(cancelled)).isEqualTo("CANCELLED");

        UUID completed = createPublished(owner, org);
        jdbc.update("update events set status = 'COMPLETED' where id = ?", completed);
        mvc.perform(putAs(owner, event(completed), toJson(with(validEvent(), "name", "Rewrite history"))))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    @DisplayName("an archived organization's events are read-only")
    void archivedOrganization() throws Exception {
        Account owner = newAccount();
        UUID org = createPrivateOrg(owner);
        UUID id = createEvent(owner, org, validEvent());
        setOrganizationStatus(org, "ARCHIVED");
        mvc.perform(putAs(owner, event(id), toJson(with(validEvent(), "name", "Archived edit")))).andExpect(status().isUnprocessableEntity());
        mvc.perform(postAs(owner, event(id) + "/publish", "")).andExpect(status().isUnprocessableEntity());
        mvc.perform(getAs(owner, event(id))).andExpect(status().isOk()).andExpect(jsonPath("$.permissions.canEdit").value(false));
    }
}
