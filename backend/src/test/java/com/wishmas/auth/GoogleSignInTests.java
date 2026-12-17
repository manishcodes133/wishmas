package com.wishmas.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.wishmas.common.exception.ApiException;
import com.wishmas.common.exception.ErrorCode;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MvcResult;

/** Sign in with Google: Google's token check is replaced by a mock, everything after it is real. */
class GoogleSignInTests extends AuthIntegrationTest {

    @MockitoBean
    GoogleIdTokenVerifier verifier;

    private MvcResult google(String email, String name) throws Exception {
        when(verifier.verify(anyString()))
                .thenReturn(new GoogleIdTokenVerifier.GoogleIdentity("sub-" + email, email, name));
        return mvc.perform(postJson("/api/v1/auth/google", json("credential", "google-id-token"))).andReturn();
    }

    @Test
    void firstGoogleSignInCreatesAVerifiedAccountAndStartsASession() throws Exception {
        String email = uniqueEmail();
        MvcResult result = google(email.toUpperCase(), "Mahi <Yadav>");

        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        String body = result.getResponse().getContentAsString();
        assertThat((String) JsonPath.read(body, "$.user.email")).isEqualTo(email);
        assertThat((Boolean) JsonPath.read(body, "$.user.emailVerified")).isTrue();
        assertThat((String) JsonPath.read(body, "$.user.fullName")).isEqualTo("Mahi  Yadav");
        assertThat(result.getResponse().getHeader(HttpHeaders.SET_COOKIE)).contains(COOKIE).contains("HttpOnly");
        // No verification e-mail is needed: Google already verified the address.
        assertThat(mailer.to(email, "VERIFY")).isEmpty();
    }

    @Test
    void googleSignInUsesAndVerifiesTheExistingAccountWithThatEmail() throws Exception {
        String email = uniqueEmail();
        register(email); // password account, not yet verified

        MvcResult result = google(email, "Someone Else");

        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        String body = result.getResponse().getContentAsString();
        assertThat((Boolean) JsonPath.read(body, "$.user.emailVerified")).isTrue();
        assertThat(jdbc.queryForObject("select count(*) from users where email = ?", Integer.class, email)).isEqualTo(1);
        // The password still works afterwards.
        assertThat(login(email, PASSWORD).getResponse().getStatus()).isEqualTo(200);
    }

    @Test
    void aRejectedGoogleTokenDoesNotSignIn() throws Exception {
        when(verifier.verify(anyString()))
                .thenThrow(new ApiException(ErrorCode.INVALID_CREDENTIALS, "Google sign-in failed. Please try again."));

        mvc.perform(postJson("/api/v1/auth/google", json("credential", "forged")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
    }

    @Test
    void authConfigIsPublicAndHidesGoogleWhenNotConfigured() throws Exception {
        mvc.perform(get("/api/v1/system/auth-config"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.googleClientId").doesNotExist());
    }
}
