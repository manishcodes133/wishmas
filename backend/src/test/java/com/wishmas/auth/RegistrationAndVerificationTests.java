package com.wishmas.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import org.junit.jupiter.api.Test;

/** Acceptance criteria 1-4: registration, duplicate rejection, password hashing, email verification. */
class RegistrationAndVerificationTests extends AuthIntegrationTest {

    @Test
    void registrationCreatesAnUnverifiedAccountAndSendsAVerificationEmail() throws Exception {
        String email = uniqueEmail();

        mvc.perform(postJson("/api/v1/auth/register", registerBody(email, PASSWORD)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.fullName").value("Test User"))
                .andExpect(jsonPath("$.emailVerified").value(false))
                .andExpect(jsonPath("$.role").value("USER"))
                // No secrets in the response, ever.
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.accessToken").doesNotExist());

        assertThat(mailer.to(email, "VERIFY")).hasSize(1);
        assertThat(mailer.last(email, "VERIFY").url()).startsWith("http://localhost:5173/verify-email?token=");
    }

    @Test
    void passwordIsStoredAsABcryptHashNeverInClearText() throws Exception {
        String email = uniqueEmail();
        register(email);

        Map<String, Object> row = jdbc.queryForMap(
                "select password_hash, terms_version, terms_accepted_at is not null as accepted from users where email = ?", email);
        String hash = (String) row.get("password_hash");

        assertThat(hash).startsWith("{bcrypt}$2");
        assertThat(hash).contains("$12$"); // cost factor 12
        assertThat(hash).doesNotContain(PASSWORD);
        assertThat(row.get("accepted")).isEqualTo(true);
        assertThat(row.get("terms_version")).isEqualTo("2026-12");
    }

    @Test
    void emailIsNormalisedAndDuplicatesAreRejectedCaseInsensitively() throws Exception {
        String email = uniqueEmail();
        register(email);

        mvc.perform(postJson("/api/v1/auth/register", registerBody(email.toUpperCase(), PASSWORD)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"));

        Integer count = jdbc.queryForObject("select count(*) from users where lower(email) = ?", Integer.class, email);
        assertThat(count).isEqualTo(1);
    }

    @Test
    void invalidRegistrationFieldsAreReportedPerField() throws Exception {
        mvc.perform(postJson(
                        "/api/v1/auth/register",
                        json(
                                "fullName", "",
                                "email", "not-an-email",
                                "password", "short",
                                "confirmPassword", "different",
                                "acceptTerms", "false")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors[*].field").value(hasItem("fullName")))
                .andExpect(jsonPath("$.errors[*].field").value(hasItem("email")))
                .andExpect(jsonPath("$.errors[*].field").value(hasItem("password")))
                .andExpect(jsonPath("$.errors[*].field").value(hasItem("acceptTerms")));
    }

    @Test
    void mismatchedConfirmationIsReportedOnConfirmPassword() throws Exception {
        mvc.perform(postJson(
                        "/api/v1/auth/register",
                        json(
                                "fullName", "Test User",
                                "email", uniqueEmail(),
                                "password", PASSWORD,
                                "confirmPassword", PASSWORD + "x",
                                "acceptTerms", "true")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("confirmPassword"))
                .andExpect(jsonPath("$.errors[0].message").value("Passwords do not match"));
    }

    @Test
    void commonAndOverlongPasswordsAreRejected() throws Exception {
        mvc.perform(postJson("/api/v1/auth/register", registerBody(uniqueEmail(), "password123")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("password"))
                .andExpect(jsonPath("$.errors[0].message").value(containsString("too common")));

        // 73 ASCII bytes: BCrypt would silently ignore the last one.
        mvc.perform(postJson("/api/v1/auth/register", registerBody(uniqueEmail(), "a1b2c3d4e5".repeat(7) + "xyz")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("password"));
    }

    @Test
    void verificationLinkVerifiesTheAccountExactlyOnce() throws Exception {
        String email = uniqueEmail();
        register(email);
        String token = mailer.last(email, "VERIFY").token();

        // The token is stored only as a SHA-256 digest.
        Integer rawStored = jdbc.queryForObject("select count(*) from auth_tokens where token_hash = ?", Integer.class, token);
        assertThat(rawStored).isZero();
        Integer hashStored = jdbc.queryForObject(
                "select count(*) from auth_tokens where token_hash = ?", Integer.class, TokenGenerator.hash(token));
        assertThat(hashStored).isEqualTo(1);

        mvc.perform(postJson("/api/v1/auth/verify-email", json("token", token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").isNotEmpty());
        assertThat(jdbc.queryForObject("select email_verified_at is not null from users where email = ?", Boolean.class, email))
                .isTrue();

        // Reuse of a consumed token is rejected.
        mvc.perform(postJson("/api/v1/auth/verify-email", json("token", token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_TOKEN"));
    }

    @Test
    void expiredAndUnknownVerificationTokensAreRejected() throws Exception {
        String email = uniqueEmail();
        register(email);
        String token = mailer.last(email, "VERIFY").token();
        jdbc.update("update auth_tokens set expires_at = now() - interval '1 minute' where token_hash = ?", TokenGenerator.hash(token));

        mvc.perform(postJson("/api/v1/auth/verify-email", json("token", token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("TOKEN_EXPIRED"));
        assertThat(jdbc.queryForObject("select email_verified_at is null from users where email = ?", Boolean.class, email))
                .isTrue();

        mvc.perform(postJson("/api/v1/auth/verify-email", json("token", "definitely-not-a-real-token")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_TOKEN"));
    }

    @Test
    void resendIssuesANewLinkAndInvalidatesThePreviousOne() throws Exception {
        String email = uniqueEmail();
        register(email);
        String first = mailer.last(email, "VERIFY").token();

        mvc.perform(postJson("/api/v1/auth/resend-verification", json("email", email)))
                .andExpect(status().isAccepted());
        String second = mailer.last(email, "VERIFY").token();

        assertThat(second).isNotEqualTo(first);
        mvc.perform(postJson("/api/v1/auth/verify-email", json("token", first)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_TOKEN"));
        mvc.perform(postJson("/api/v1/auth/verify-email", json("token", second))).andExpect(status().isOk());
    }

    @Test
    void resendGivesTheSameAnswerForUnknownAndAlreadyVerifiedAddresses() throws Exception {
        String unknown = uniqueEmail();
        String verified = uniqueEmail();
        register(verified);
        verifyEmail(verified);
        int mailsBefore = mailer.to(verified, "VERIFY").size();

        String unknownBody = mvc.perform(postJson("/api/v1/auth/resend-verification", json("email", unknown)))
                .andExpect(status().isAccepted())
                .andReturn().getResponse().getContentAsString();
        String verifiedBody = mvc.perform(postJson("/api/v1/auth/resend-verification", json("email", verified)))
                .andExpect(status().isAccepted())
                .andReturn().getResponse().getContentAsString();

        assertThat(unknownBody).isEqualTo(verifiedBody);
        assertThat(mailer.to(unknown, "VERIFY")).isEmpty();
        assertThat(mailer.to(verified, "VERIFY")).hasSize(mailsBefore);
    }
}
