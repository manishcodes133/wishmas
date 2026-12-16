package com.wishmas.invitations;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.wishmas.organizations.OrganizationIntegrationTest;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Support for invitation tests: real HTTP API, PostgreSQL and Redis, with a capturing invitation mailer. */
@Import(InvitationIntegrationTest.InvitationMailTestConfig.class)
abstract class InvitationIntegrationTest extends OrganizationIntegrationTest {

    @TestConfiguration(proxyBeanMethods = false)
    static class InvitationMailTestConfig {
        @Bean
        @Primary
        CapturingInvitationMailer capturingInvitationMailer() {
            return new CapturingInvitationMailer();
        }
    }

    @Autowired
    protected CapturingInvitationMailer invitationMail;

    static String base(UUID organizationId) {
        return "/api/v1/organizations/" + organizationId + "/invitations";
    }

    static String inviteBody(String role, boolean sendEmail, String message, String... emails) {
        StringBuilder list = new StringBuilder();
        for (String email : emails) {
            if (list.length() > 0) list.append(',');
            list.append('"').append(email).append('"');
        }
        StringBuilder body = new StringBuilder("{\"emails\":[").append(list).append("],\"sendEmail\":").append(sendEmail);
        if (role != null) body.append(",\"role\":\"").append(role).append('"');
        if (message != null) body.append(",\"message\":\"").append(message).append('"');
        return body.append('}').toString();
    }

    /** POST an invitation as {@code actor}; returns the raw result so tests can assert any status. */
    MvcResult inviteRaw(Account actor, UUID organizationId, String role, boolean sendEmail, String... emails) throws Exception {
        return mvc.perform(postAs(actor, base(organizationId), inviteBody(role, sendEmail, null, emails))).andReturn();
    }

    /** Invites one address as a MEMBER, expects success, returns the invitation id. */
    UUID inviteOk(Account actor, UUID organizationId, String role, String email) throws Exception {
        MvcResult result = mvc.perform(postAs(actor, base(organizationId), inviteBody(role, true, null, email)))
                .andExpect(status().isOk())
                .andReturn();
        String outcome = JsonPath.read(result.getResponse().getContentAsString(), "$.results[0].outcome");
        if (!"CREATED".equals(outcome)) {
            throw new AssertionError("Expected CREATED but got " + outcome + ": " + result.getResponse().getContentAsString());
        }
        return invitationId(organizationId, email);
    }

    UUID invitationId(UUID organizationId, String email) {
        return jdbc.queryForObject(
                "select id from organization_invitations where organization_id = ? and invited_email = ? order by created_at desc limit 1",
                UUID.class, organizationId, email);
    }

    String invitationStatus(UUID invitationId) {
        return jdbc.queryForObject("select status from organization_invitations where id = ?", String.class, invitationId);
    }

    long membershipCount(UUID organizationId, Account user) {
        return jdbc.queryForObject(
                "select count(*) from memberships where organization_id = ? and user_id = ?", Long.class, organizationId, user.id());
    }

    /** The raw token that was e-mailed to {@code email}. */
    String emailedToken(String email) {
        return CapturingInvitationMailer.tokenOf(invitationMail.last(email));
    }

    void expire(UUID invitationId) {
        jdbc.update("update organization_invitations set expires_at = now() - interval '1 hour' where id = ?", invitationId);
    }

    /** Moves the last-sent time back so the resend cooldown no longer applies. */
    void skipCooldown(UUID invitationId) {
        jdbc.update("update organization_invitations set last_sent_at = now() - interval '10 minutes' where id = ?", invitationId);
    }

    MockHttpServletRequestBuilder preview(String token) {
        return get("/api/v1/invitations/" + token);
    }

    MockHttpServletRequestBuilder acceptAs(Account account, String token) {
        return post("/api/v1/invitations/" + token + "/accept").header(HttpHeaders.AUTHORIZATION, account.authorization());
    }

    MockHttpServletRequestBuilder declineAs(Account account, String token) {
        return post("/api/v1/invitations/" + token + "/decline").header(HttpHeaders.AUTHORIZATION, account.authorization());
    }

    MockHttpServletRequestBuilder resendAs(Account account, UUID organizationId, UUID invitationId, boolean sendEmail) {
        return post(base(organizationId) + "/" + invitationId + "/resend?sendEmail=" + sendEmail)
                .header(HttpHeaders.AUTHORIZATION, account.authorization())
                .contentType(MediaType.APPLICATION_JSON);
    }

    MockHttpServletRequestBuilder revokeAs(Account account, UUID organizationId, UUID invitationId) {
        return delete(base(organizationId) + "/" + invitationId).header(HttpHeaders.AUTHORIZATION, account.authorization());
    }

    /** A new, verified, signed-in account with a chosen address (used to be "the invited person"). */
    Account accountWithEmail(String email) throws Exception {
        MvcResult session = registerVerifyLogin(email);
        UUID id = UUID.fromString(JsonPath.read(session.getResponse().getContentAsString(), "$.user.id"));
        return new Account(id, email, bearer(session));
    }
}
