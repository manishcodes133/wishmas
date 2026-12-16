package com.wishmas.invitations;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.wishmas.auth.TokenGenerator;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

class InvitationCreationTests extends InvitationIntegrationTest {

    @Test
    @DisplayName("an owner can invite by e-mail; only the token's hash is stored")
    void ownerInvites() throws Exception {
        Account owner = newAccount();
        UUID org = createPrivateOrg(owner);
        String email = uniqueEmail();

        mvc.perform(postAs(owner, base(org), inviteBody(null, true, "Welcome aboard", email)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.created").value(1))
                .andExpect(jsonPath("$.results[0].outcome").value("CREATED"))
                .andExpect(jsonPath("$.results[0].invitation.role").value("MEMBER"))
                .andExpect(jsonPath("$.results[0].invitation.status").value("PENDING"))
                // an e-mailed invitation never leaks its link into the API response
                .andExpect(jsonPath("$.results[0].inviteLink").doesNotExist());

        String raw = emailedToken(email);
        assertThat(raw).hasSizeGreaterThanOrEqualTo(40);
        assertThat(invitationMail.last(email).link()).startsWith("http://localhost:5173/invitations/");
        String stored = jdbc.queryForObject("select token_hash from organization_invitations where invited_email = ?", String.class, email);
        assertThat(stored).isEqualTo(TokenGenerator.hash(raw)).isNotEqualTo(raw);
        assertThat(jdbc.queryForObject("select count(*) from organization_invitations where token_hash = ? or personal_message = ?", Long.class, raw, raw))
                .isZero();
        assertThat(jdbc.queryForObject("select invitation_type from organization_invitations where invited_email = ?", String.class, email))
                .isEqualTo("ORGANIZATION");
    }

    @Test
    @DisplayName("private groups produce PRIVATE_GROUP invitations on the same model")
    void privateGroupType() throws Exception {
        Account owner = newAccount();
        UUID org = createOrg(owner, "Family " + UUID.randomUUID().toString().substring(0, 6), "PRIVATE_GROUP", "PRIVATE");
        String email = uniqueEmail();
        inviteOk(owner, org, null, email);
        assertThat(jdbc.queryForObject("select invitation_type from organization_invitations where invited_email = ?", String.class, email))
                .isEqualTo("PRIVATE_GROUP");
    }

    @Test
    @DisplayName("an admin can invite a regular member but not an admin or an owner")
    void adminAuthority() throws Exception {
        Account owner = newAccount();
        Account admin = newAccount();
        UUID org = createPrivateOrg(owner);
        addMember(org, admin, "ADMIN");

        String email = uniqueEmail();
        inviteOk(admin, org, "MEMBER", email);

        mvc.perform(postAs(admin, base(org), inviteBody("ADMIN", true, null, uniqueEmail())))
                .andExpect(status().isForbidden());
        mvc.perform(postAs(admin, base(org), inviteBody("OWNER", true, null, uniqueEmail())))
                .andExpect(status().isForbidden());
        // Not even the owner can hand out ownership through an invitation.
        mvc.perform(postAs(owner, base(org), inviteBody("OWNER", true, null, uniqueEmail())))
                .andExpect(status().isUnprocessableContent());
        // The owner can invite an admin.
        inviteOk(owner, org, "ADMIN", uniqueEmail());
    }

    @Test
    @DisplayName("ordinary members and outsiders cannot invite, and cannot tell private organizations exist")
    void unauthorized() throws Exception {
        Account owner = newAccount();
        Account member = newAccount();
        Account outsider = newAccount();
        UUID org = createPrivateOrg(owner);
        addMember(org, member, "MEMBER");
        String target = uniqueEmail();

        mvc.perform(postAs(member, base(org), inviteBody(null, true, null, target))).andExpect(status().isForbidden());
        mvc.perform(postAs(outsider, base(org), inviteBody(null, true, null, target))).andExpect(status().isNotFound());
        mvc.perform(postAs(outsider, base(UUID.randomUUID()), inviteBody(null, true, null, target))).andExpect(status().isNotFound());
        mvc.perform(post(base(org)).contentType("application/json").content(inviteBody(null, true, null, target)))
                .andExpect(status().isUnauthorized());
        assertThat(jdbc.queryForObject("select count(*) from organization_invitations where invited_email = ?", Long.class, target)).isZero();
        assertThat(invitationMail.to(target)).isEmpty();
    }

    @Test
    @DisplayName("an existing active member cannot be invited again")
    void alreadyMember() throws Exception {
        Account owner = newAccount();
        Account member = newAccount();
        UUID org = createPrivateOrg(owner);
        addMember(org, member, "MEMBER");

        mvc.perform(postAs(owner, base(org), inviteBody(null, true, null, member.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.created").value(0))
                .andExpect(jsonPath("$.results[0].outcome").value("ALREADY_MEMBER"));
        assertThat(invitationMail.to(member.email())).isEmpty();
    }

    @Test
    @DisplayName("a duplicate pending invitation is rejected, whatever the e-mail casing")
    void duplicatePending() throws Exception {
        Account owner = newAccount();
        UUID org = createPrivateOrg(owner);
        String email = uniqueEmail();
        inviteOk(owner, org, null, email);

        mvc.perform(postAs(owner, base(org), inviteBody(null, true, null, email.toUpperCase())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.results[0].outcome").value("ALREADY_INVITED"));
        assertThat(jdbc.queryForObject("select count(*) from organization_invitations where organization_id = ? and invited_email = ?", Long.class, org, email))
                .isEqualTo(1);
        assertThat(invitationMail.to(email)).hasSize(1);
    }

    @Test
    @DisplayName("the database itself refuses two pending invitations for one address")
    void uniqueIndexBackstop() throws Exception {
        Account owner = newAccount();
        UUID org = createPrivateOrg(owner);
        String email = uniqueEmail();
        inviteOk(owner, org, null, email);
        DataIntegrityViolationException failure = assertThrows(
                DataIntegrityViolationException.class,
                () -> jdbc.update(
                        "insert into organization_invitations (id, organization_id, invitation_type, invited_email, invited_by_user_id, membership_role, token_hash,"
                                + " status, delivery_status, expires_at, created_at, updated_at, version) values (?, ?, 'ORGANIZATION', ?, ?, 'MEMBER', ?, 'PENDING', 'NOT_SENT', now() + interval '1 day', now(), now(), 0)",
                        UUID.randomUUID(), org, email, owner.id(), UUID.randomUUID().toString()));
        assertThat(failure).isNotNull();
        // ...and an invitation can never carry the OWNER role.
        assertThrows(
                DataIntegrityViolationException.class,
                () -> jdbc.update(
                        "insert into organization_invitations (id, organization_id, invitation_type, invited_email, invited_by_user_id, membership_role, token_hash,"
                                + " status, delivery_status, expires_at, created_at, updated_at, version) values (?, ?, 'ORGANIZATION', ?, ?, 'OWNER', ?, 'PENDING', 'NOT_SENT', now() + interval '1 day', now(), now(), 0)",
                        UUID.randomUUID(), org, uniqueEmail(), owner.id(), UUID.randomUUID().toString()));
    }

    @Test
    @DisplayName("bulk invitations report every recipient individually, failures included")
    void bulkPartialFailure() throws Exception {
        Account owner = newAccount();
        Account member = newAccount();
        UUID org = createPrivateOrg(owner);
        addMember(org, member, "MEMBER");
        String fresh = uniqueEmail();
        String pending = uniqueEmail();
        inviteOk(owner, org, null, pending);

        mvc.perform(postAs(owner, base(org), inviteBody(null, true, null, fresh, member.email(), pending, fresh)))
                .andExpect(status().isOk())
                // the repeated address inside the request is de-duplicated, not double-sent
                .andExpect(jsonPath("$.results.length()").value(3))
                .andExpect(jsonPath("$.created").value(1))
                .andExpect(jsonPath("$.failed").value(2))
                .andExpect(jsonPath("$.results[0].outcome").value("CREATED"))
                .andExpect(jsonPath("$.results[1].outcome").value("ALREADY_MEMBER"))
                .andExpect(jsonPath("$.results[2].outcome").value("ALREADY_INVITED"));
        assertThat(invitationMail.to(fresh)).hasSize(1);
    }

    @Test
    @DisplayName("bulk size is bounded and malformed addresses are rejected before anything is created")
    void bulkBounds() throws Exception {
        Account owner = newAccount();
        UUID org = createPrivateOrg(owner);
        String[] tooMany = new String[21];
        for (int i = 0; i < tooMany.length; i++) tooMany[i] = uniqueEmail();

        mvc.perform(postAs(owner, base(org), inviteBody(null, true, null, tooMany))).andExpect(status().isUnprocessableContent());
        String good = uniqueEmail();
        mvc.perform(postAs(owner, base(org), inviteBody(null, true, null, good, "not-an-email")))
                .andExpect(status().isBadRequest());
        mvc.perform(postAs(owner, base(org), "{\"emails\":[]}")).andExpect(status().isBadRequest());
        assertThat(jdbc.queryForObject("select count(*) from organization_invitations where organization_id = ?", Long.class, org)).isZero();
        assertThat(invitationMail.to(good)).isEmpty();
    }

    @Test
    @DisplayName("link-only invitations return the link once, send no e-mail and store only the hash")
    void linkOnly() throws Exception {
        Account owner = newAccount();
        UUID org = createPrivateOrg(owner);
        String email = uniqueEmail();

        var result = mvc.perform(postAs(owner, base(org), inviteBody(null, false, null, email)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.results[0].outcome").value("CREATED"))
                .andExpect(jsonPath("$.results[0].invitation.deliveryStatus").value("NOT_SENT"))
                .andReturn();
        String link = JsonPath.read(result.getResponse().getContentAsString(), "$.results[0].inviteLink");
        String token = link.substring(link.lastIndexOf('/') + 1);

        assertThat(link).startsWith("http://localhost:5173/invitations/");
        assertThat(invitationMail.to(email)).isEmpty();
        assertThat(jdbc.queryForObject("select token_hash from organization_invitations where invited_email = ?", String.class, email))
                .isEqualTo(TokenGenerator.hash(token));
        // The link works for preview, but the list never shows it again.
        mvc.perform(preview(token)).andExpect(status().isOk());
        String listed = mvc.perform(getAs(owner, base(org))).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(listed).doesNotContain(token).doesNotContain("inviteLink").doesNotContain("tokenHash").doesNotContain("token_hash");
    }

    @Test
    @DisplayName("an expired pending invitation does not block inviting the same address again")
    void expiredDoesNotBlock() throws Exception {
        Account owner = newAccount();
        UUID org = createPrivateOrg(owner);
        String email = uniqueEmail();
        UUID first = inviteOk(owner, org, null, email);
        expire(first);

        UUID second = inviteOk(owner, org, null, email);
        assertThat(second).isNotEqualTo(first);
        assertThat(invitationStatus(first)).isEqualTo("EXPIRED");
        assertThat(invitationStatus(second)).isEqualTo("PENDING");
    }

    @Test
    @DisplayName("an archived organization accepts no new invitations")
    void archived() throws Exception {
        Account owner = newAccount();
        UUID org = createPrivateOrg(owner);
        mvc.perform(putAs(owner, "/api/v1/organizations/" + org + "/status", "{\"status\":\"ARCHIVED\"}")).andExpect(status().isOk());
        mvc.perform(postAs(owner, base(org), inviteBody(null, true, null, uniqueEmail()))).andExpect(status().isUnprocessableContent());
    }
}
