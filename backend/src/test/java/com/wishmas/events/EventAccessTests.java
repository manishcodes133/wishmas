package com.wishmas.events;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class EventAccessTests extends EventIntegrationTest {

    @Test
    @DisplayName("events are visible only to members; drafts only to organizers; members get read-only permissions")
    void visibility() throws Exception {
        Account owner = newAccount();
        Account member = newAccount();
        Account outsider = newAccount();
        UUID org = createPrivateOrg(owner);
        addMember(org, member, "MEMBER");
        UUID draft = createEvent(owner, org, with(validEvent(), "name", "Secret draft"));
        UUID published = createPublished(owner, org);

        mvc.perform(getAs(member, event(published)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.permissions.canEdit").value(false))
                .andExpect(jsonPath("$.permissions.canCancel").value(false));
        mvc.perform(getAs(member, event(draft))).andExpect(status().isNotFound());
        mvc.perform(getAs(outsider, event(published))).andExpect(status().isNotFound());
        mvc.perform(getAs(outsider, event(published) + "/dashboard")).andExpect(status().isNotFound());
        mvc.perform(getAs(outsider, events(org))).andExpect(status().isNotFound());

        mvc.perform(getAs(member, events(org)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[*].name", not(hasItem("Secret draft"))));
        mvc.perform(getAs(member, events(org) + "?status=DRAFT")).andExpect(jsonPath("$.totalItems").value(0));
        mvc.perform(getAs(owner, events(org))).andExpect(jsonPath("$.totalItems").value(2));
    }

    @Test
    @DisplayName("suspended members are blocked from reading and acting")
    void suspendedMember() throws Exception {
        Account owner = newAccount();
        Account suspendedAdmin = newAccount();
        UUID org = createPrivateOrg(owner);
        addMember(org, suspendedAdmin, "ADMIN", "SUSPENDED");
        UUID id = createPublished(owner, org);

        mvc.perform(getAs(suspendedAdmin, event(id))).andExpect(status().isForbidden());
        mvc.perform(getAs(suspendedAdmin, events(org))).andExpect(status().isForbidden());
        mvc.perform(postAs(suspendedAdmin, event(id) + "/cancel", "{\"reason\":\"Suspended but trying\"}")).andExpect(status().isForbidden());
        mvc.perform(postAs(suspendedAdmin, events(org), toJson(validEvent()))).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("tenant isolation: an event id never bypasses the organization check")
    void tenantIsolation() throws Exception {
        Account ownerA = newAccount();
        Account ownerB = newAccount();
        UUID orgA = createPrivateOrg(ownerA);
        UUID orgB = createPrivateOrg(ownerB);
        UUID eventA = createPublished(ownerA, orgA);
        createPublished(ownerB, orgB);

        mvc.perform(getAs(ownerB, event(eventA))).andExpect(status().isNotFound());
        mvc.perform(postAs(ownerB, event(eventA) + "/cancel", "{\"reason\":\"Not my event\"}")).andExpect(status().isNotFound());
        mvc.perform(postAs(ownerB, event(eventA) + "/registration/open?override=true", "")).andExpect(status().isNotFound());
        mvc.perform(getAs(ownerB, events(orgB))).andExpect(jsonPath("$.totalItems").value(1));
        mvc.perform(getAs(ownerB, event(UUID.randomUUID()))).andExpect(status().isNotFound());
        org.assertj.core.api.Assertions.assertThat(eventStatus(eventA)).isEqualTo("UPCOMING");
    }

    @Test
    @DisplayName("listing: filters, search (wildcards escaped), sorting, pagination and filter validation")
    void listing() throws Exception {
        Account owner = newAccount();
        UUID org = createPrivateOrg(owner);
        createEvent(owner, org, with(validEvent(), "name", "Alpha swap", "eventType", "GIFT_EXCHANGE"));
        createPublished(owner, org);
        createEvent(owner, org, with(validEvent(), "name", "Zulu party", "eventType", "CHRISTMAS_CELEBRATION", "hasBudgetLimit", false));

        mvc.perform(getAs(owner, events(org) + "?type=GIFT_EXCHANGE")).andExpect(jsonPath("$.totalItems").value(1));
        mvc.perform(getAs(owner, events(org) + "?status=UPCOMING")).andExpect(jsonPath("$.items[0].name").value("Office Secret Santa"));
        mvc.perform(getAs(owner, events(org) + "?search=zulu")).andExpect(jsonPath("$.totalItems").value(1));
        mvc.perform(getAs(owner, events(org) + "?search=%25")).andExpect(jsonPath("$.totalItems").value(0));
        mvc.perform(getAs(owner, events(org) + "?sort=name&order=asc")).andExpect(jsonPath("$.items[0].name").value("Alpha swap"));
        mvc.perform(getAs(owner, events(org) + "?size=2&page=1")).andExpect(jsonPath("$.items.length()").value(1));
        mvc.perform(getAs(owner, events(org) + "?status=BOGUS")).andExpect(status().isBadRequest());
        mvc.perform(getAs(owner, events(org) + "?type=BOGUS")).andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("dashboard: real progress, milestones and attention flags; history and publish issues for organizers only")
    void dashboard() throws Exception {
        Account owner = newAccount();
        Account member = newAccount();
        UUID org = createPrivateOrg(owner);
        addMember(org, member, "MEMBER");
        UUID id = createPublished(owner, org);

        mvc.perform(getAs(owner, event(id) + "/dashboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.progressStep").value(1))
                .andExpect(jsonPath("$.registrationPhase").value("NOT_YET_OPEN"))
                .andExpect(jsonPath("$.attention", hasItem("REGISTRATION_OPENS_SOON")))
                .andExpect(jsonPath("$.milestones.length()").value(6))
                .andExpect(jsonPath("$.history.length()").value(2))
                .andExpect(jsonPath("$.event.participantCount").value(0));
        mvc.perform(getAs(member, event(id) + "/dashboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.history.length()").value(0));

        UUID draft = createEvent(owner, org, with(validEvent(), "name", "Draft dash", "giftExchangeAt", null, "revealScheduledAt", null));
        mvc.perform(getAs(owner, event(draft) + "/dashboard"))
                .andExpect(jsonPath("$.progressStep").value(0))
                .andExpect(jsonPath("$.publishIssues[0].field").value("giftExchangeAt"));
    }
}
