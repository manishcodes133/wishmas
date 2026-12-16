package com.wishmas.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MvcResult;

/** Acceptance criterion 9 (password recovery) plus password change. */
class PasswordRecoveryTests extends AuthIntegrationTest {

    private static final String NEW_PASSWORD = "a brand new passphrase 77";

    private String requestReset(String email) throws Exception {
        mvc.perform(postJson("/api/v1/auth/forgot-password", json("email", email))).andExpect(status().isAccepted());
        return mailer.last(email, "RESET").token();
    }

    private String resetBody(String token, String password, String confirm) {
        return json("token", token, "password", password, "confirmPassword", confirm);
    }

    @Test
    void forgotPasswordGivesTheSameAnswerWhetherOrNotTheAccountExists() throws Exception {
        String known = uniqueEmail();
        String unknown = uniqueEmail();
        register(known);

        String knownBody = mvc.perform(postJson("/api/v1/auth/forgot-password", json("email", known)))
                .andExpect(status().isAccepted())
                .andReturn().getResponse().getContentAsString();
        String unknownBody = mvc.perform(postJson("/api/v1/auth/forgot-password", json("email", unknown)))
                .andExpect(status().isAccepted())
                .andReturn().getResponse().getContentAsString();

        assertThat(knownBody).isEqualTo(unknownBody);
        assertThat(mailer.to(known, "RESET")).hasSize(1);
        assertThat(mailer.to(unknown, "RESET")).isEmpty();
    }

    @Test
    void resetTokenIsValidatedWithoutBeingConsumed() throws Exception {
        String email = uniqueEmail();
        register(email);
        String token = requestReset(email);

        mvc.perform(postJson("/api/v1/auth/reset-password/validate", json("token", token))).andExpect(status().isOk());
        mvc.perform(postJson("/api/v1/auth/reset-password/validate", json("token", token))).andExpect(status().isOk());
        mvc.perform(postJson("/api/v1/auth/reset-password/validate", json("token", "nope")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_TOKEN"));
    }

    @Test
    void passwordCanBeResetOnceAndTheNewPasswordWorks() throws Exception {
        String email = uniqueEmail();
        register(email);
        String token = requestReset(email);

        mvc.perform(postJson("/api/v1/auth/reset-password", resetBody(token, NEW_PASSWORD, NEW_PASSWORD)))
                .andExpect(status().isOk());

        assertThat(login(email, NEW_PASSWORD).getResponse().getStatus()).isEqualTo(200);
        assertThat(login(email, PASSWORD).getResponse().getStatus()).isEqualTo(401);

        // Single use.
        mvc.perform(postJson("/api/v1/auth/reset-password", resetBody(token, "yet another passphrase 99", "yet another passphrase 99")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_TOKEN"));
        mvc.perform(postJson("/api/v1/auth/reset-password/validate", json("token", token))).andExpect(status().isBadRequest());
        assertThat(login(email, NEW_PASSWORD).getResponse().getStatus()).isEqualTo(200);
    }

    @Test
    void resetRequiresMatchingStrongPasswordsAndKeepsTheTokenUsable() throws Exception {
        String email = uniqueEmail();
        register(email);
        String token = requestReset(email);

        mvc.perform(postJson("/api/v1/auth/reset-password", resetBody(token, NEW_PASSWORD, NEW_PASSWORD + "x")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field").value(hasItem("confirmPassword")));
        mvc.perform(postJson("/api/v1/auth/reset-password", resetBody(token, "short", "short")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field").value(hasItem("password")));

        // A failed attempt does not burn the link.
        mvc.perform(postJson("/api/v1/auth/reset-password", resetBody(token, NEW_PASSWORD, NEW_PASSWORD)))
                .andExpect(status().isOk());
    }

    @Test
    void expiredResetTokensAreRejected() throws Exception {
        String email = uniqueEmail();
        register(email);
        String token = requestReset(email);
        jdbc.update("update auth_tokens set expires_at = now() - interval '1 second' where token_hash = ?", TokenGenerator.hash(token));

        mvc.perform(postJson("/api/v1/auth/reset-password", resetBody(token, NEW_PASSWORD, NEW_PASSWORD)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("TOKEN_EXPIRED"));
        assertThat(login(email, PASSWORD).getResponse().getStatus()).isEqualTo(200);
    }

    @Test
    void aNewResetRequestInvalidatesTheOlderLink() throws Exception {
        String email = uniqueEmail();
        register(email);
        String first = requestReset(email);
        String second = requestReset(email);

        mvc.perform(postJson("/api/v1/auth/reset-password", resetBody(first, NEW_PASSWORD, NEW_PASSWORD)))
                .andExpect(status().isBadRequest());
        mvc.perform(postJson("/api/v1/auth/reset-password", resetBody(second, NEW_PASSWORD, NEW_PASSWORD)))
                .andExpect(status().isOk());
    }

    @Test
    void aVerificationTokenCannotResetAPassword() throws Exception {
        String email = uniqueEmail();
        register(email);
        String verificationToken = mailer.last(email, "VERIFY").token();

        mvc.perform(postJson("/api/v1/auth/reset-password", resetBody(verificationToken, NEW_PASSWORD, NEW_PASSWORD)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_TOKEN"));
    }

    @Test
    void resettingThePasswordSignsTheAccountOutEverywhere() throws Exception {
        String email = uniqueEmail();
        MvcResult session = registerVerifyLogin(email);
        String token = requestReset(email);

        mvc.perform(postJson("/api/v1/auth/reset-password", resetBody(token, NEW_PASSWORD, NEW_PASSWORD)))
                .andExpect(status().isOk());

        mvc.perform(refreshRequest(refreshToken(session))).andExpect(status().isUnauthorized());
    }

    // --------------------------------------------------------------- change password

    @Test
    void changingPasswordKeepsThisSessionAndEndsTheOthers() throws Exception {
        String email = uniqueEmail();
        MvcResult current = registerVerifyLogin(email);
        MvcResult other = login(email, PASSWORD);

        mvc.perform(postJson(
                                "/api/v1/auth/change-password",
                                json("currentPassword", PASSWORD, "password", NEW_PASSWORD, "confirmPassword", NEW_PASSWORD))
                        .header(HttpHeaders.AUTHORIZATION, bearer(current)))
                .andExpect(status().isOk());

        assertThat(login(email, NEW_PASSWORD).getResponse().getStatus()).isEqualTo(200);
        assertThat(login(email, PASSWORD).getResponse().getStatus()).isEqualTo(401);
        mvc.perform(refreshRequest(refreshToken(other))).andExpect(status().isUnauthorized());
        mvc.perform(refreshRequest(refreshToken(current))).andExpect(status().isOk());
    }

    @Test
    void changingPasswordValidatesTheCurrentPasswordAndTheNewOne() throws Exception {
        MvcResult session = registerVerifyLogin(uniqueEmail());

        mvc.perform(postJson(
                                "/api/v1/auth/change-password",
                                json("currentPassword", "not my password 123", "password", NEW_PASSWORD, "confirmPassword", NEW_PASSWORD))
                        .header(HttpHeaders.AUTHORIZATION, bearer(session)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("currentPassword"));

        mvc.perform(postJson(
                                "/api/v1/auth/change-password",
                                json("currentPassword", PASSWORD, "password", PASSWORD, "confirmPassword", PASSWORD))
                        .header(HttpHeaders.AUTHORIZATION, bearer(session)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("password"));

        mvc.perform(postJson(
                                "/api/v1/auth/change-password",
                                json("currentPassword", PASSWORD, "password", NEW_PASSWORD, "confirmPassword", "mismatch mismatch"))
                        .header(HttpHeaders.AUTHORIZATION, bearer(session)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("confirmPassword"));
    }

    @Test
    void changingPasswordRequiresAuthentication() throws Exception {
        mvc.perform(postJson(
                        "/api/v1/auth/change-password",
                        json("currentPassword", PASSWORD, "password", NEW_PASSWORD, "confirmPassword", NEW_PASSWORD)))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/auth/change-password")).andExpect(status().isUnauthorized());
    }
}
