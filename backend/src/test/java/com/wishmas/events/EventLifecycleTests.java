package com.wishmas.events;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class EventLifecycleTests extends EventIntegrationTest {

    @Test
    @DisplayName("the allowed transition table follows the event path and has no exits from terminal states")
    void transitionTable() {
        assertThat(EventLifecycle.isAllowed(EventStatus.DRAFT, EventStatus.UPCOMING)).isTrue();
        assertThat(EventLifecycle.isAllowed(EventStatus.UPCOMING, EventStatus.REGISTRATION_OPEN)).isTrue();
        assertThat(EventLifecycle.isAllowed(EventStatus.REGISTRATION_CLOSED, EventStatus.MATCHING)).isTrue();
        assertThat(EventLifecycle.isAllowed(EventStatus.DRAFT, EventStatus.REGISTRATION_OPEN)).isFalse();
        assertThat(EventLifecycle.isAllowed(EventStatus.UPCOMING, EventStatus.DRAFT)).isFalse();
        assertThat(EventLifecycle.isAllowed(EventStatus.REGISTRATION_OPEN, EventStatus.MATCHING)).isFalse();
        for (EventStatus to : EventStatus.values()) {
            assertThat(EventLifecycle.isAllowed(EventStatus.CANCELLED, to)).isFalse();
            assertThat(EventLifecycle.isAllowed(EventStatus.COMPLETED, to)).isFalse();
        }
    }

    @Test
    @DisplayName("full manual path: publish → open (override) → close, each step recorded with its actor")
    void manualPath() throws Exception {
        Account owner = newAccount();
        UUID org = createPrivateOrg(owner);
        UUID id = createEvent(owner, org, validEvent());

        mvc.perform(postAs(owner, event(id) + "/publish", "")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("UPCOMING"));
        mvc.perform(postAs(owner, event(id) + "/publish", "")).andExpect(status().isConflict());

        mvc.perform(postAs(owner, event(id) + "/registration/open", "")).andExpect(status().isUnprocessableEntity());
        assertThat(eventStatus(id)).isEqualTo("UPCOMING");
        mvc.perform(postAs(owner, event(id) + "/registration/open?override=true", ""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REGISTRATION_OPEN"));
        assertThat(jdbc.queryForObject(
                        "select override_used from event_status_changes where event_id = ? and to_status = 'REGISTRATION_OPEN'", Boolean.class, id))
                .isTrue();

        mvc.perform(postAs(owner, event(id) + "/registration/close", ""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REGISTRATION_CLOSED"));
        mvc.perform(postAs(owner, event(id) + "/registration/close", "")).andExpect(status().isConflict());
        mvc.perform(postAs(owner, event(id) + "/registration/open?override=true", "")).andExpect(status().isConflict());

        assertThat(historyCount(id)).isEqualTo(4); // created, published, opened, closed
        assertThat(jdbc.queryForObject("select count(*) from event_status_changes where event_id = ? and actor_user_id = ?", Integer.class, id, owner.id()))
                .isEqualTo(4);
        assertThat(eventStatus(id)).isEqualTo("REGISTRATION_CLOSED"); // nothing pretends matching happened
    }

    @Test
    @DisplayName("an open on schedule needs no override, and the window must not already be over")
    void openOnTime() throws Exception {
        Account owner = newAccount();
        UUID org = createPrivateOrg(owner);
        UUID id = createPublished(owner, org);
        shiftRegistration(id, "now() - interval '1 hour'", "now() + interval '5 days'");
        mvc.perform(postAs(owner, event(id) + "/registration/open", "")).andExpect(status().isOk());

        UUID late = createPublished(owner, org);
        shiftRegistration(late, "now() - interval '3 days'", "now() - interval '1 day'");
        mvc.perform(postAs(owner, event(late) + "/registration/open?override=true", "")).andExpect(status().isUnprocessableEntity());
    }

    @Test
    @DisplayName("publishing needs the key dates; a draft whose opening time has passed opens straight away")
    void publishRules() throws Exception {
        Account owner = newAccount();
        UUID org = createPrivateOrg(owner);
        UUID incomplete = createEvent(owner, org, with(validEvent(), "registrationOpensAt", null));
        mvc.perform(postAs(owner, event(incomplete) + "/publish", ""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("registrationOpensAt"));
        assertThat(eventStatus(incomplete)).isEqualTo("DRAFT");

        UUID started = createEvent(owner, org, with(validEvent(), "name", "Already started", "registrationOpensAt", day(-1)));
        mvc.perform(postAs(owner, event(started) + "/publish", "")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("REGISTRATION_OPEN"));
        assertThat(jdbc.queryForObject(
                        "select actor_user_id is null from event_status_changes where event_id = ? and to_status = 'REGISTRATION_OPEN'", Boolean.class, started))
                .isTrue();
    }

    @Test
    @DisplayName("cancel needs a reason, keeps the event and history, and cannot be undone or applied to completed events")
    void cancelling() throws Exception {
        Account owner = newAccount();
        UUID org = createPrivateOrg(owner);
        UUID id = createPublished(owner, org);

        mvc.perform(postAs(owner, event(id) + "/cancel", "{\"reason\":\"\"}")).andExpect(status().isBadRequest());
        mvc.perform(postAs(owner, event(id) + "/cancel", "{\"reason\":\"Too few people this year\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.cancellationReason").value("Too few people this year"));
        mvc.perform(postAs(owner, event(id) + "/cancel", "{\"reason\":\"Again please\"}")).andExpect(status().isConflict());
        mvc.perform(postAs(owner, event(id) + "/publish", "")).andExpect(status().isConflict());
        mvc.perform(postAs(owner, event(id) + "/registration/open?override=true", "")).andExpect(status().isConflict());
        assertThat(jdbc.queryForObject(
                        "select reason from event_status_changes where event_id = ? and to_status = 'CANCELLED'", String.class, id))
                .isEqualTo("Too few people this year");

        UUID done = createPublished(owner, org);
        jdbc.update("update events set status = 'COMPLETED' where id = ?", done);
        mvc.perform(postAs(owner, event(done) + "/cancel", "{\"reason\":\"Changed our minds\"}")).andExpect(status().isConflict());
        assertThat(eventStatus(done)).isEqualTo("COMPLETED");
    }

    @Test
    @DisplayName("members cannot publish, open, close or cancel")
    void membersCannotDriveLifecycle() throws Exception {
        Account owner = newAccount();
        Account member = newAccount();
        UUID org = createPrivateOrg(owner);
        addMember(org, member, "MEMBER");
        UUID draft = createEvent(owner, org, validEvent());
        UUID published = createPublished(owner, org);

        // Drafts are invisible to members, so they are not even told one exists.
        mvc.perform(postAs(member, event(draft) + "/publish", "")).andExpect(status().isNotFound());
        mvc.perform(postAs(member, event(published) + "/registration/open?override=true", "")).andExpect(status().isForbidden());
        mvc.perform(postAs(member, event(published) + "/registration/close", "")).andExpect(status().isForbidden());
        mvc.perform(postAs(member, event(published) + "/cancel", "{\"reason\":\"I do not like it\"}")).andExpect(status().isForbidden());
        assertThat(eventStatus(draft)).isEqualTo("DRAFT");
        assertThat(eventStatus(published)).isEqualTo("UPCOMING");
    }

    @Test
    @DisplayName("scheduler opens and closes on time, is idempotent, skips drafts and inactive organizations, never matches")
    void scheduler() throws Exception {
        Account owner = newAccount();
        UUID org = createPrivateOrg(owner);
        UUID due = createPublished(owner, org);
        shiftRegistration(due, "now() - interval '1 minute'", "now() + interval '2 days'");
        UUID wholeWindowPast = createPublished(owner, org);
        shiftRegistration(wholeWindowPast, "now() - interval '2 days'", "now() - interval '1 day'");
        UUID notYet = createPublished(owner, org);
        UUID draft = createEvent(owner, org, with(validEvent(), "name", "Draft only"));
        shiftRegistration(draft, "now() - interval '1 minute'", "now() + interval '2 days'");

        Account otherOwner = newAccount();
        UUID suspendedOrg = createPrivateOrg(otherOwner);
        UUID frozen = createPublished(otherOwner, suspendedOrg);
        shiftRegistration(frozen, "now() - interval '1 minute'", "now() + interval '2 days'");
        setOrganizationStatus(suspendedOrg, "SUSPENDED");

        scheduler.runOnce(Instant.now());
        assertThat(eventStatus(due)).isEqualTo("REGISTRATION_OPEN");
        assertThat(eventStatus(wholeWindowPast)).isEqualTo("REGISTRATION_CLOSED");
        assertThat(eventStatus(notYet)).isEqualTo("UPCOMING");
        assertThat(eventStatus(draft)).isEqualTo("DRAFT");
        assertThat(eventStatus(frozen)).isEqualTo("UPCOMING");
        int historyAfterFirstRun = jdbc.queryForObject("select count(*) from event_status_changes", Integer.class);

        scheduler.runOnce(Instant.now());
        assertThat(jdbc.queryForObject("select count(*) from event_status_changes", Integer.class)).isEqualTo(historyAfterFirstRun);
        assertThat(eventStatus(wholeWindowPast)).isEqualTo("REGISTRATION_CLOSED");

        assertThat(jdbc.queryForObject(
                        "select count(*) from event_status_changes where event_id = ? and actor_user_id is null", Integer.class, wholeWindowPast))
                .isEqualTo(2);
        assertThat(jdbc.queryForObject("select count(*) from events where status in ('MATCHING','ACTIVE')", Integer.class)).isZero();
    }
}
