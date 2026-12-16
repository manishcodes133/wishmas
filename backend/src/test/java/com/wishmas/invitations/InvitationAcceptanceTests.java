package com.wishmas.invitations;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.wishmas.auth.TokenGenerator;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

class InvitationAcceptanceTests extends InvitationIntegrationTest {

    /** Inserts a PENDING invitation directly, for states the API correctly refuses to create. */
    private String insertPending(UUID org, Account inviter, String email, String role) {
        String raw = TokenGenerator.newToken();
        jdbc.update(
                "insert into organization_invitations (id, organization_id, invitation_type, invited_email, invited_by_user_id, membership_role, token_hash,"
                        + " status, delivery_status, expires_at, created_at, updated_at, version)"
                        + " values (?, ?, 'ORGANIZATION', ?, ?, ?, ?, 'PENDING', 'NOT_SENT', now() + interval '1 day', now(), now(), 0)",
                UUID.randomUUID(), org, email, inviter.id(), role, TokenGenerator.hash(raw));
        return raw;
    }

    @Test
    @DisplayName("the invited account accepts and becomes a member with exactly the invited role")
    void acceptCreatesMembership() throws Exception {
        Account owner = newAccount();
        UUID org = createPrivateOrg(owner);
        Account invitee = newAccount();
        UUID invitation = inviteOk(owner, org, "ADMIN", invitee.email());
        String token = emailedToken(invitee.email());

        mvc.perform(acceptAs(invitee, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.organizationId").value(org.toString()))
                .andExpect(jsonPath("$.role").value("ADMIN"));

        assertThat(membershipRole(org, invitee)).isEqualTo("ADMIN");
        assertThat(membershipStatus(org, invitee)).isEqualTo("ACTIVE");
        assertThat(invitationStatus(invitation)).isEqualTo("ACCEPTED");
        mvc.perform(getAs(invitee, "/api/v1/organizations/" + org)).andExpect(status().isOk());
        assertThat(jdbc.queryForObject("select count(*) from memberships where organization_id = ? and role = 'OWNER'", Long.class, org))
                .isEqualTo(1);
    }

    @Test
    @DisplayName("a brand-new user can register, verify and accept")
    void newUserRegistersAndAccepts() throws Exception {
        Account owner = newAccount();
        UUID org = createPrivateOrg(owner);
        String email = uniqueEmail();
        inviteOk(owner, org, null, email);
        String token = emailedToken(email);

        Account invitee = accountWithEmail(email);
        mvc.perform(acceptAs(invitee, token)).andExpect(status().isOk());
        assertThat(membershipRole(org, invitee)).isEqualTo("MEMBER");
    }

    @Test
    @DisplayName("a different account cannot accept or decline, and nothing changes")
    void wrongEmailRejected() throws Exception {
        Account owner = newAccount();
        UUID org = createPrivateOrg(owner);
        String email = uniqueEmail();
        UUID invitation = inviteOk(owner, org, null, email);
        String token = emailedToken(email);
        Account stranger = newAccount();

        mvc.perform(acceptAs(stranger, token)).andExpect(status().isForbidden());
        mvc.perform(declineAs(stranger, token)).andExpect(status().isForbidden());

        assertThat(membershipCount(org, stranger)).isZero();
        assertThat(invitationStatus(invitation)).isEqualTo("PENDING");
        Account invitee = accountWithEmail(email);
        mvc.perform(acceptAs(invitee, token)).andExpect(status().isOk());
    }

    @Test
    @DisplayName("an account that has not verified the invited address cannot accept")
    void unverifiedRejected() throws Exception {
        Account owner = newAccount();
        UUID org = createPrivateOrg(owner);
        String email = uniqueEmail();
        inviteOk(owner, org, null, email);
        String token = emailedToken(email);

        register(email);
        MvcResult session = login(email, PASSWORD);
        Account unverified = new Account(
                UUID.fromString(JsonPath.read(session.getResponse().getContentAsString(), "$.user.id")), email, bearer(session));

        mvc.perform(acceptAs(unverified, token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("EMAIL_NOT_VERIFIED"));
        assertThat(membershipCount(org, unverified)).isZero();
    }

    @Test
    @DisplayName("accepting and declining require authentication")
    void requiresAuthentication() throws Exception {
        Account owner = newAccount();
        UUID org = createPrivateOrg(owner);
        String email = uniqueEmail();
        inviteOk(owner, org, null, email);
        String token = emailedToken(email);

        mvc.perform(MockMvcRequestBuilders.post("/api/v1/invitations/" + token + "/accept")).andExpect(status().isUnauthorized());
        mvc.perform(MockMvcRequestBuilders.post("/api/v1/invitations/" + token + "/decline")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("expired, revoked, declined and already accepted invitations cannot be accepted")
    void deadInvitations() throws Exception {
        Account owner = newAccount();
        UUID org = createPrivateOrg(owner);

        Account expiredUser = newAccount();
        UUID expiredId = inviteOk(owner, org, null, expiredUser.email());
        String expiredToken = emailedToken(expiredUser.email());
        expire(expiredId);
        mvc.perform(acceptAs(expiredUser, expiredToken)).andExpect(status().isConflict());
        assertThat(membershipCount(org, expiredUser)).isZero();

        Account revokedUser = newAccount();
        UUID revokedId = inviteOk(owner, org, null, revokedUser.email());
        String revokedToken = emailedToken(revokedUser.email());
        mvc.perform(revokeAs(owner, org, revokedId)).andExpect(status().isNoContent());
        mvc.perform(acceptAs(revokedUser, revokedToken)).andExpect(status().isConflict());
        assertThat(membershipCount(org, revokedUser)).isZero();

        Account declinedUser = newAccount();
        inviteOk(owner, org, null, declinedUser.email());
        String declinedToken = emailedToken(declinedUser.email());
        mvc.perform(declineAs(declinedUser, declinedToken)).andExpect(status().isNoContent());
        mvc.perform(acceptAs(declinedUser, declinedToken)).andExpect(status().isConflict());
        mvc.perform(declineAs(declinedUser, declinedToken)).andExpect(status().isConflict());
        assertThat(membershipCount(org, declinedUser)).isZero();

        Account usedUser = newAccount();
        inviteOk(owner, org, null, usedUser.email());
        String usedToken = emailedToken(usedUser.email());
        mvc.perform(acceptAs(usedUser, usedToken)).andExpect(status().isOk());
        mvc.perform(acceptAs(usedUser, usedToken)).andExpect(status().isConflict());
        assertThat(membershipCount(org, usedUser)).isEqualTo(1);
    }

    @Test
    @DisplayName("an already-active member cannot get a second membership or a promotion")
    void duplicateMembershipPrevented() throws Exception {
        Account owner = newAccount();
        UUID org = createPrivateOrg(owner);
        Account member = newAccount();
        addMember(org, member, "MEMBER");
        String raw = insertPending(org, owner, member.email(), "ADMIN");

        mvc.perform(acceptAs(member, raw)).andExpect(status().isConflict());

        assertThat(membershipCount(org, member)).isEqualTo(1);
        assertThat(membershipRole(org, member)).isEqualTo("MEMBER");
    }

    @Test
    @DisplayName("someone who left can rejoin through a new invitation; a suspended member cannot")
    void rejoinAndSuspended() throws Exception {
        Account owner = newAccount();
        UUID org = createPrivateOrg(owner);

        Account leaver = newAccount();
        addMember(org, leaver, "ADMIN", "LEFT");
        inviteOk(owner, org, "MEMBER", leaver.email());
        mvc.perform(acceptAs(leaver, emailedToken(leaver.email()))).andExpect(status().isOk());
        assertThat(membershipCount(org, leaver)).isEqualTo(1);
        assertThat(membershipStatus(org, leaver)).isEqualTo("ACTIVE");
        assertThat(membershipRole(org, leaver)).isEqualTo("MEMBER");

        Account suspended = newAccount();
        addMember(org, suspended, "MEMBER", "SUSPENDED");
        String raw = insertPending(org, owner, suspended.email(), "MEMBER");
        mvc.perform(acceptAs(suspended, raw)).andExpect(status().isForbidden());
        assertThat(membershipStatus(org, suspended)).isEqualTo("SUSPENDED");
    }

    @Test
    @DisplayName("an invitation is void once its sender lost the authority to send it")
    void inviterLostAuthority() throws Exception {
        Account owner = newAccount();
        Account admin = newAccount();
        UUID org = createPrivateOrg(owner);
        UUID adminMembership = addMember(org, admin, "ADMIN");
        Account invitee = newAccount();
        inviteOk(admin, org, "MEMBER", invitee.email());
        String token = emailedToken(invitee.email());

        jdbc.update("update memberships set role = 'MEMBER' where id = ?", adminMembership);

        mvc.perform(acceptAs(invitee, token)).andExpect(status().isUnprocessableContent());
        assertThat(membershipCount(org, invitee)).isZero();
    }

    @Test
    @DisplayName("an archived organization cannot be joined")
    void archivedOrganization() throws Exception {
        Account owner = newAccount();
        UUID org = createPrivateOrg(owner);
        Account invitee = newAccount();
        inviteOk(owner, org, null, invitee.email());
        String token = emailedToken(invitee.email());
        mvc.perform(putAs(owner, "/api/v1/organizations/" + org + "/status", "{\"status\":\"ARCHIVED\"}")).andExpect(status().isOk());

        mvc.perform(acceptAs(invitee, token)).andExpect(status().isUnprocessableContent());
        assertThat(membershipCount(org, invitee)).isZero();
    }

    @Test
    @DisplayName("concurrent acceptance of one invitation creates exactly one membership")
    void concurrentAcceptance() throws Exception {
        Account owner = newAccount();
        UUID org = createPrivateOrg(owner);
        Account invitee = newAccount();
        UUID invitation = inviteOk(owner, org, null, invitee.email());
        String token = emailedToken(invitee.email());

        int attempts = 6;
        ExecutorService pool = Executors.newFixedThreadPool(attempts);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> futures = new ArrayList<>();
        for (int i = 0; i < attempts; i++) {
            Callable<Integer> call = () -> {
                start.await();
                return mvc.perform(acceptAs(invitee, token)).andReturn().getResponse().getStatus();
            };
            futures.add(pool.submit(call));
        }
        start.countDown();
        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> future : futures) {
            statuses.add(future.get());
        }
        pool.shutdown();

        assertThat(statuses.stream().filter(s -> s == 200).count()).as("statuses: %s", statuses).isEqualTo(1);
        assertThat(statuses.stream().filter(s -> s == 409).count()).as("statuses: %s", statuses).isEqualTo(attempts - 1);
        assertThat(membershipCount(org, invitee)).isEqualTo(1);
        assertThat(invitationStatus(invitation)).isEqualTo("ACCEPTED");
    }

    // ------------------------------------------------------------------ preview

    @Test
    @DisplayName("the preview shows safe details without signing in, never ids, hashes or the full address")
    void previewIsSafe() throws Exception {
        Account owner = newAccount();
        UUID org = createPrivateOrg(owner);
        String email = uniqueEmail();
        inviteOk(owner, org, null, email);
        String token = emailedToken(email);

        String body = mvc.perform(preview(token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.organizationName").exists())
                .andExpect(jsonPath("$.invitedBy").exists())
                .andExpect(jsonPath("$.expiresAt").exists())
                .andExpect(jsonPath("$.invitedEmailHint").value(email.charAt(0) + "***" + email.substring(email.indexOf('@'))))
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertThat(body)
                .doesNotContain(email)
                .doesNotContain(org.toString())
                .doesNotContain(owner.id().toString())
                .doesNotContain("tokenHash")
                .doesNotContain("contactEmail");
        assertThat(mvc.perform(preview(token)).andReturn().getResponse().getHeader(HttpHeaders.CACHE_CONTROL)).contains("no-store");
    }

    @Test
    @DisplayName("unknown or malformed tokens are 404; a stale bearer token does not break the preview")
    void previewUnknown() throws Exception {
        mvc.perform(preview("A".repeat(43))).andExpect(status().isNotFound());
        mvc.perform(preview("short")).andExpect(status().isNotFound());

        Account owner = newAccount();
        UUID org = createPrivateOrg(owner);
        String email = uniqueEmail();
        inviteOk(owner, org, null, email);
        mvc.perform(preview(emailedToken(email)).header(HttpHeaders.AUTHORIZATION, "Bearer not.a.valid.token")).andExpect(status().isOk());
    }

    @Test
    @DisplayName("lifecycle states show in the preview; a revoked invitation reveals nothing about the organization")
    void previewStates() throws Exception {
        Account owner = newAccount();
        UUID org = createPrivateOrg(owner);

        String expiredEmail = uniqueEmail();
        UUID expiredId = inviteOk(owner, org, null, expiredEmail);
        expire(expiredId);
        mvc.perform(preview(emailedToken(expiredEmail))).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("EXPIRED"));

        String revokedEmail = uniqueEmail();
        UUID revokedId = inviteOk(owner, org, null, revokedEmail);
        mvc.perform(revokeAs(owner, org, revokedId)).andExpect(status().isNoContent());
        mvc.perform(preview(emailedToken(revokedEmail)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REVOKED"))
                .andExpect(jsonPath("$.organizationName").doesNotExist())
                .andExpect(jsonPath("$.invitedBy").doesNotExist());

        Account invitee = newAccount();
        inviteOk(owner, org, null, invitee.email());
        String token = emailedToken(invitee.email());
        mvc.perform(acceptAs(invitee, token)).andExpect(status().isOk());
        mvc.perform(preview(token)).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ACCEPTED"));
    }
}
