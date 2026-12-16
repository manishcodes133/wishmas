package com.wishmas.invitations;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class InvitationManagementTests extends InvitationIntegrationTest {

    @Test
    @DisplayName("admins list invitations with filters, search and pagination; members and outsiders cannot")
    void listing() throws Exception {
        Account owner = newAccount();
        Account admin = newAccount();
        Account member = newAccount();
        Account outsider = newAccount();
        UUID org = createPrivateOrg(owner);
        addMember(org, admin, "ADMIN");
        addMember(org, member, "MEMBER");

        String findMe = "findme-" + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
        inviteOk(owner, org, null, findMe);
        UUID declined = inviteOk(owner, org, null, uniqueEmail());
        UUID revoked = inviteOk(owner, org, null, uniqueEmail());
        UUID expired = inviteOk(owner, org, null, uniqueEmail());
        mvc.perform(revokeAs(owner, org, revoked)).andExpect(status().isNoContent());
        expire(expired);
        jdbc.update("update organization_invitations set status = 'DECLINED', declined_at = now() where id = ?", declined);

        mvc.perform(getAs(admin, base(org))).andExpect(status().isOk()).andExpect(jsonPath("$.totalItems").value(4));
        mvc.perform(getAs(admin, base(org) + "?status=PENDING")).andExpect(jsonPath("$.totalItems").value(1));
        mvc.perform(getAs(admin, base(org) + "?status=EXPIRED"))
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].status").value("EXPIRED"));
        mvc.perform(getAs(admin, base(org) + "?status=REVOKED")).andExpect(jsonPath("$.totalItems").value(1));
        mvc.perform(getAs(admin, base(org) + "?status=DECLINED")).andExpect(jsonPath("$.totalItems").value(1));
        mvc.perform(getAs(admin, base(org) + "?search=findme-"))
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].invitedEmail").value(findMe));
        mvc.perform(getAs(admin, base(org) + "?search=%25")).andExpect(jsonPath("$.totalItems").value(0));
        mvc.perform(getAs(admin, base(org) + "?size=2&page=1"))
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.hasNext").value(false));
        mvc.perform(getAs(admin, base(org) + "?status=BOGUS")).andExpect(status().isBadRequest());

        mvc.perform(getAs(member, base(org))).andExpect(status().isForbidden());
        mvc.perform(getAs(outsider, base(org))).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("tenant isolation: an invitation id from another organization is not reachable")
    void tenantIsolation() throws Exception {
        Account ownerA = newAccount();
        Account ownerB = newAccount();
        UUID orgA = createPrivateOrg(ownerA);
        UUID orgB = createPrivateOrg(ownerB);
        UUID inOrgA = inviteOk(ownerA, orgA, null, uniqueEmail());

        mvc.perform(revokeAs(ownerB, orgB, inOrgA)).andExpect(status().isNotFound());
        mvc.perform(resendAs(ownerB, orgB, inOrgA, true)).andExpect(status().isNotFound());
        mvc.perform(revokeAs(ownerB, orgA, inOrgA)).andExpect(status().isNotFound());
        mvc.perform(getAs(ownerB, base(orgA))).andExpect(status().isNotFound());
        assertThat(invitationStatus(inOrgA)).isEqualTo("PENDING");
        mvc.perform(getAs(ownerB, base(orgB))).andExpect(jsonPath("$.totalItems").value(0));
    }

    @Test
    @DisplayName("revoking stops the link for good; admins may only revoke member invitations")
    void revoking() throws Exception {
        Account owner = newAccount();
        Account admin = newAccount();
        Account member = newAccount();
        UUID org = createPrivateOrg(owner);
        addMember(org, admin, "ADMIN");
        addMember(org, member, "MEMBER");

        String memberEmail = uniqueEmail();
        UUID memberInvite = inviteOk(admin, org, "MEMBER", memberEmail);
        String token = emailedToken(memberEmail);
        mvc.perform(revokeAs(member, org, memberInvite)).andExpect(status().isForbidden());
        mvc.perform(revokeAs(admin, org, memberInvite)).andExpect(status().isNoContent());
        assertThat(invitationStatus(memberInvite)).isEqualTo("REVOKED");
        mvc.perform(preview(token)).andExpect(jsonPath("$.status").value("REVOKED"));
        mvc.perform(revokeAs(admin, org, memberInvite)).andExpect(status().isConflict());

        UUID adminInvite = inviteOk(owner, org, "ADMIN", uniqueEmail());
        mvc.perform(revokeAs(admin, org, adminInvite)).andExpect(status().isForbidden());
        assertThat(invitationStatus(adminInvite)).isEqualTo("PENDING");
        mvc.perform(revokeAs(owner, org, adminInvite)).andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("resend is rate limited by a cooldown")
    void resendCooldown() throws Exception {
        Account owner = newAccount();
        UUID org = createPrivateOrg(owner);
        String email = uniqueEmail();
        UUID invitation = inviteOk(owner, org, null, email);

        mvc.perform(resendAs(owner, org, invitation, true))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"));
        assertThat(invitationMail.to(email)).hasSize(1);

        skipCooldown(invitation);
        mvc.perform(resendAs(owner, org, invitation, true)).andExpect(status().isOk());
        assertThat(invitationMail.to(email)).hasSize(2);
        mvc.perform(resendAs(owner, org, invitation, true)).andExpect(status().isTooManyRequests());
    }

    @Test
    @DisplayName("resending rotates the token: the old link dies, the new one works, expiry restarts")
    void resendRotatesToken() throws Exception {
        Account owner = newAccount();
        UUID org = createPrivateOrg(owner);
        Account invitee = newAccount();
        UUID invitation = inviteOk(owner, org, null, invitee.email());
        String oldToken = emailedToken(invitee.email());
        String oldHash = jdbc.queryForObject("select token_hash from organization_invitations where id = ?", String.class, invitation);
        jdbc.update("update organization_invitations set expires_at = now() + interval '1 minute' where id = ?", invitation);
        skipCooldown(invitation);

        String response = mvc.perform(resendAs(owner, org, invitation, true))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.invitation.sendCount").value(2))
                .andExpect(jsonPath("$.inviteLink").doesNotExist())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String newToken = emailedToken(invitee.email());

        assertThat(newToken).isNotEqualTo(oldToken);
        assertThat(response).doesNotContain(newToken).doesNotContain(oldToken);
        assertThat(jdbc.queryForObject("select token_hash from organization_invitations where id = ?", String.class, invitation))
                .isNotEqualTo(oldHash);
        assertThat(jdbc.queryForObject(
                        "select expires_at > now() + interval '6 days' from organization_invitations where id = ?", Boolean.class, invitation))
                .isTrue();

        mvc.perform(preview(oldToken)).andExpect(status().isNotFound());
        mvc.perform(acceptAs(invitee, oldToken)).andExpect(status().isNotFound());
        mvc.perform(acceptAs(invitee, newToken)).andExpect(status().isOk());
        assertThat(membershipCount(org, invitee)).isEqualTo(1);
    }

    @Test
    @DisplayName("only pending invitations can be resent; admins cannot resend admin invitations")
    void resendRules() throws Exception {
        Account owner = newAccount();
        Account admin = newAccount();
        UUID org = createPrivateOrg(owner);
        addMember(org, admin, "ADMIN");

        UUID revoked = inviteOk(owner, org, null, uniqueEmail());
        mvc.perform(revokeAs(owner, org, revoked)).andExpect(status().isNoContent());
        skipCooldown(revoked);
        mvc.perform(resendAs(owner, org, revoked, true)).andExpect(status().isConflict());

        UUID expired = inviteOk(owner, org, null, uniqueEmail());
        expire(expired);
        skipCooldown(expired);
        mvc.perform(resendAs(owner, org, expired, true)).andExpect(status().isConflict());

        UUID adminInvite = inviteOk(owner, org, "ADMIN", uniqueEmail());
        skipCooldown(adminInvite);
        mvc.perform(resendAs(admin, org, adminInvite, true)).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("resending without e-mail returns a fresh one-time link and sends nothing")
    void resendAsLink() throws Exception {
        Account owner = newAccount();
        UUID org = createPrivateOrg(owner);
        String email = uniqueEmail();
        UUID invitation = inviteOk(owner, org, null, email);
        skipCooldown(invitation);

        String response = mvc.perform(resendAs(owner, org, invitation, false))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.invitation.deliveryStatus").value("NOT_SENT"))
                .andExpect(jsonPath("$.inviteLink").exists())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String link = JsonPath.read(response, "$.inviteLink");
        assertThat(invitationMail.to(email)).hasSize(1);
        mvc.perform(preview(link.substring(link.lastIndexOf('/') + 1))).andExpect(status().isOk());
    }
}
