package com.wishmas.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MvcResult;

/** Rate limiting, schema, and acceptance criterion 13: no sensitive tokens in responses or logs. */
@ExtendWith(OutputCaptureExtension.class)
class AuthSecurityTests extends AuthIntegrationTest {

    @Test
    void repeatedFailedLoginsForOneAccountAreRateLimited() throws Exception {
        String email = uniqueEmail();
        register(email);

        for (int attempt = 1; attempt <= 5; attempt++) {
            assertThat(login(email, "wrong password " + attempt + " xx").getResponse().getStatus()).isEqualTo(401);
        }
        mvc.perform(postJson("/api/v1/auth/login", json("email", email, "password", PASSWORD)))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("RATE_LIMITED"))
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER));
    }

    @Test
    void recoveryAndVerificationRequestsAreRateLimitedPerAddress() throws Exception {
        String email = uniqueEmail();
        for (int i = 0; i < 3; i++) {
            mvc.perform(postJson("/api/v1/auth/forgot-password", json("email", email))).andExpect(status().isAccepted());
        }
        mvc.perform(postJson("/api/v1/auth/forgot-password", json("email", email)))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER));

        String other = uniqueEmail();
        for (int i = 0; i < 3; i++) {
            mvc.perform(postJson("/api/v1/auth/resend-verification", json("email", other))).andExpect(status().isAccepted());
        }
        mvc.perform(postJson("/api/v1/auth/resend-verification", json("email", other))).andExpect(status().isTooManyRequests());
    }

    @Test
    void repeatedRegistrationAttemptsForOneAddressAreRateLimited() throws Exception {
        String email = uniqueEmail();
        register(email);
        for (int i = 0; i < 2; i++) {
            mvc.perform(postJson("/api/v1/auth/register", registerBody(email, PASSWORD))).andExpect(status().isConflict());
        }
        mvc.perform(postJson("/api/v1/auth/register", registerBody(email, PASSWORD))).andExpect(status().isTooManyRequests());
    }

    @Test
    void refreshTokensAreRateLimited() throws Exception {
        String token = refreshToken(registerVerifyLogin(uniqueEmail()));
        for (int i = 0; i < 30; i++) {
            // Unknown tokens answer 401 but still count against the budget of that token value.
            mvc.perform(refreshRequest(token + "x")).andExpect(status().isUnauthorized());
        }
        mvc.perform(refreshRequest(token + "x")).andExpect(status().isTooManyRequests());
    }

    @Test
    void schemaHasTheExpectedConstraints() {
        assertThat(jdbc.queryForObject(
                        "select count(*) from pg_indexes where indexname in ('uq_users_email','uq_auth_tokens_token_hash','uq_refresh_tokens_token_hash')",
                        Integer.class))
                .isEqualTo(3);
        assertThat(jdbc.queryForObject(
                        "select count(*) from information_schema.table_constraints where constraint_type = 'FOREIGN KEY' "
                                + "and table_name in ('auth_tokens','refresh_tokens','user_avatars')",
                        Integer.class))
                .isEqualTo(3);
        List<String> applied = jdbc.queryForList(
                "select version from flyway_schema_history where success order by installed_rank", String.class);
        assertThat(applied).contains("1", "2");
    }

    @Test
    void uppercaseEmailsAreRejectedByTheDatabaseItselfAsTheLastLineOfDefence() {
        try {
            jdbc.update(
                    "insert into users (id, email, password_hash, full_name, terms_accepted_at, terms_version, created_at, updated_at) "
                            + "values (gen_random_uuid(), 'UPPER@EXAMPLE.COM', 'x', 'x', now(), 'v', now(), now())");
            throw new AssertionError("expected a check-constraint violation");
        } catch (org.springframework.dao.DataIntegrityViolationException expected) {
            assertThat(expected.getMessage()).contains("ck_users_email_lowercase");
        }
    }

    @Test
    void noSecretsAppearInResponsesOrLogsDuringTheWholeLifecycle(CapturedOutput output) throws Exception {
        String email = uniqueEmail();
        String newPassword = "a totally different passphrase 55";

        MvcResult registered = mvc.perform(postJson("/api/v1/auth/register", registerBody(email, PASSWORD))).andReturn();
        String verifyToken = mailer.last(email, "VERIFY").token();
        mvc.perform(postJson("/api/v1/auth/verify-email", json("token", verifyToken)));
        MvcResult login = login(email, PASSWORD);
        String refresh = refreshToken(login);
        String access = accessToken(login);
        MvcResult refreshed = mvc.perform(refreshRequest(refresh)).andReturn();
        // Provoke errors too: bad login, replay of a rotated token (revokes the session), garbage bearer token.
        login(email, "wrong password 123456");
        ageRotation(refresh, 60);
        mvc.perform(refreshRequest(refresh));
        mvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + access + "tampered"));
        mvc.perform(postJson("/api/v1/auth/forgot-password", json("email", email)));
        String resetToken = mailer.last(email, "RESET").token();
        mvc.perform(postJson("/api/v1/auth/reset-password", json("token", resetToken, "password", newPassword, "confirmPassword", newPassword)));

        List<String> secrets = List.of(PASSWORD, newPassword, verifyToken, resetToken, refresh, refreshToken(refreshed), access);
        List<String> outputs = List.of(
                output.getAll(),
                registered.getResponse().getContentAsString(),
                login.getResponse().getContentAsString(),
                refreshed.getResponse().getContentAsString());

        for (String secret : secrets) {
            assertThat(output.getAll()).as("log output must not contain a secret").doesNotContain(secret);
        }
        // Responses may contain the access token (that is their job) but never passwords, hashes or the refresh token.
        for (String body : outputs) {
            assertThat(body).doesNotContain(PASSWORD).doesNotContain(newPassword).doesNotContain(refresh)
                    .doesNotContain(verifyToken).doesNotContain(resetToken).doesNotContain("{bcrypt}");
        }
        // The one log line about token reuse names the session family, never the token.
        assertThat(output.getAll()).contains("Refresh token reuse detected");
    }
}
