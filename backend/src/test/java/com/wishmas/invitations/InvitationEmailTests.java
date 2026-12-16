package com.wishmas.invitations;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.wishmas.memberships.MembershipRole;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

class InvitationEmailTests extends InvitationIntegrationTest {

    private static final String LINK = "http://localhost:5173/invitations/SECRET-TOKEN-VALUE";

    private static InvitationMessage sample(String org, String inviter, String note) {
        return new InvitationMessage(
                UUID.randomUUID(), 1, "pat@example.com", org, inviter, MembershipRole.MEMBER, note, Instant.parse("2027-01-10T09:30:00Z"), LINK);
    }

    private String deliveryStatus(UUID invitation) {
        return jdbc.queryForObject("select delivery_status from organization_invitations where id = ?", String.class, invitation);
    }

    @Test
    @DisplayName("the e-mail has the branding, organization, inviter, link, expiry and security note")
    void templateContent() {
        InvitationEmailTemplate.Rendered mail = InvitationEmailTemplate.render(sample("Acme Corp", "Sam Jones", "See you there!"));

        assertThat(mail.subject()).isEqualTo("Sam Jones invited you to join Acme Corp on Wishmas");
        for (String body : new String[] {mail.text(), mail.html()}) {
            assertThat(body)
                    .contains("Wishmas")
                    .contains("Acme Corp")
                    .contains("Sam Jones")
                    .contains(LINK)
                    .contains("10 January 2027")
                    .contains("See you there!")
                    .contains("ignore this email");
        }
        assertThat(mail.html()).contains("Accept invitation").contains("<a href=\"" + LINK + "\"");
    }

    @Test
    @DisplayName("user-supplied text cannot inject markup or e-mail headers")
    void templateEscapes() {
        InvitationEmailTemplate.Rendered mail = InvitationEmailTemplate.render(
                sample("<script>alert(1)</script>Evil\r\nBcc: x@y.z", "Mallory\nBcc: a@b.c", "<img src=x onerror=alert(1)>"));

        assertThat(mail.html()).doesNotContain("<script>").doesNotContain("<img").contains("&lt;script&gt;");
        assertThat(mail.subject()).doesNotContain("\r").doesNotContain("\n");
    }

    @Test
    @DisplayName("a delivery failure is recorded and visible, the invitation survives, and resending fixes it")
    void deliveryFailure() throws Exception {
        Account owner = newAccount();
        UUID org = createPrivateOrg(owner);
        String email = uniqueEmail();

        invitationMail.setFailing(true);
        try {
            mvc.perform(postAs(owner, base(org), inviteBody(null, true, null, email)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.results[0].outcome").value("CREATED"));
        } finally {
            invitationMail.setFailing(false);
        }
        UUID invitation = invitationId(org, email);
        assertThat(invitationMail.to(email)).isEmpty();
        assertThat(deliveryStatus(invitation)).isEqualTo("FAILED");
        mvc.perform(getAs(owner, base(org))).andExpect(jsonPath("$.items[0].deliveryStatus").value("FAILED"));

        skipCooldown(invitation);
        mvc.perform(resendAs(owner, org, invitation, true)).andExpect(status().isOk());
        assertThat(invitationMail.to(email)).hasSize(1);
        assertThat(deliveryStatus(invitation)).isEqualTo("SENT");
    }

    @Test
    @DisplayName("successful delivery is recorded as SENT")
    void deliverySuccess() throws Exception {
        Account owner = newAccount();
        UUID org = createPrivateOrg(owner);
        UUID invitation = inviteOk(owner, org, null, uniqueEmail());
        assertThat(deliveryStatus(invitation)).isEqualTo("SENT");
    }

    @Test
    @DisplayName("raw tokens and links never reach the application log, on success or failure")
    void tokensAreNotLogged() throws Exception {
        Logger root = (Logger) LoggerFactory.getLogger(Logger.ROOT_LOGGER_NAME);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        // Wishmas' own loggers at their most verbose. (Framework DEBUG logging prints request URLs,
        // which contain the token for the public preview; it must never be enabled in production.)
        Logger wishmas = (Logger) LoggerFactory.getLogger("com.wishmas");
        Level previous = wishmas.getLevel();
        wishmas.setLevel(Level.DEBUG);
        root.addAppender(appender);
        try {
            Account owner = newAccount();
            UUID org = createPrivateOrg(owner);
            Account invitee = newAccount();
            inviteOk(owner, org, null, invitee.email());
            String okToken = emailedToken(invitee.email());
            mvc.perform(preview(okToken)).andExpect(status().isOk());
            mvc.perform(acceptAs(invitee, okToken)).andExpect(status().isOk());
            mvc.perform(acceptAs(invitee, okToken)).andExpect(status().isConflict());

            String failEmail = uniqueEmail();
            invitationMail.setFailing(true);
            try {
                inviteOk(owner, org, null, failEmail);
            } finally {
                invitationMail.setFailing(false);
            }
            UUID failed = invitationId(org, failEmail);
            skipCooldown(failed);
            mvc.perform(resendAs(owner, org, failed, true)).andExpect(status().isOk());
            String resentToken = emailedToken(failEmail);

            assertThat(appender.list).isNotEmpty();
            for (ILoggingEvent event : appender.list) {
                assertThat(event.getFormattedMessage()).doesNotContain(okToken).doesNotContain(resentToken).doesNotContain("/invitations/");
            }
        } finally {
            root.detachAppender(appender);
            wishmas.setLevel(previous);
        }
    }

    @Test
    @DisplayName("the link base URL comes from configuration, not code")
    void linkUsesConfiguredBase() throws Exception {
        Account owner = newAccount();
        UUID org = createPrivateOrg(owner);
        String email = uniqueEmail();
        inviteOk(owner, org, null, email);
        // application-test.yml sets wishmas.auth.frontend-base-url; production sets FRONTEND_BASE_URL.
        assertThat(invitationMail.last(email).link()).isEqualTo("http://localhost:5173/invitations/" + emailedToken(email));
    }
}
