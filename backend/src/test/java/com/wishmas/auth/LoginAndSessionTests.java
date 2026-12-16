package com.wishmas.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.wishmas.security.RequiresVerifiedEmail;
import jakarta.servlet.http.Cookie;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Acceptance criteria 5-8 and 10: login, token expiry, refresh rotation, logout, protected routes. */
@Import(LoginAndSessionTests.VerifiedProbeController.class)
class LoginAndSessionTests extends AuthIntegrationTest {

    /** Stands in for a future participation endpoint (join event, edit wishlist, ...). */
    @RestController
    @RequiresVerifiedEmail
    static class VerifiedProbeController {
        @GetMapping("/api/v1/test/verified-probe")
        String probe() {
            return "ok";
        }
    }

    @Autowired
    JwtEncoder jwtEncoder;

    @Autowired
    JwtDecoder jwtDecoder;

    // ---------------------------------------------------------------- login

    @Test
    void loginReturnsAShortLivedAccessTokenAndASecureRefreshCookie() throws Exception {
        String email = uniqueEmail();
        MvcResult result = registerVerifyLogin(email);

        String body = result.getResponse().getContentAsString();
        assertThat((String) JsonPath.read(body, "$.tokenType")).isEqualTo("Bearer");
        assertThat((Integer) JsonPath.read(body, "$.expiresIn")).isEqualTo(900);
        assertThat((String) JsonPath.read(body, "$.user.email")).isEqualTo(email);
        assertThat((Boolean) JsonPath.read(body, "$.user.emailVerified")).isTrue();

        // Access token: signed JWT, 15 minutes, carries identity and session only.
        Jwt jwt = jwtDecoder.decode(accessToken(result));
        assertThat(jwt.getClaimAsString("iss")).isEqualTo("wishmas");
        assertThat(jwt.getExpiresAt()).isEqualTo(jwt.getIssuedAt().plusSeconds(900));
        assertThat(jwt.<List<String>>getClaim("roles")).containsExactly("USER");
        assertThat(jwt.getClaims()).doesNotContainKeys("email", "name", "password");

        // Refresh token: only in an HttpOnly, SameSite=Strict cookie scoped to the auth API.
        String cookie = result.getResponse().getHeader(HttpHeaders.SET_COOKIE);
        assertThat(cookie).contains("HttpOnly").contains("SameSite=Strict").contains("Path=/api/v1/auth");
        assertThat(body).doesNotContain(refreshToken(result));
        assertThat(result.getResponse().getHeader(HttpHeaders.CACHE_CONTROL)).isEqualTo("no-store");

        // Stored hashed.
        assertThat(jdbc.queryForObject(
                        "select count(*) from refresh_tokens where token_hash = ?", Integer.class, refreshToken(result)))
                .isZero();
        assertThat(jdbc.queryForObject(
                        "select count(*) from refresh_tokens where token_hash = ?",
                        Integer.class,
                        TokenGenerator.hash(refreshToken(result))))
                .isEqualTo(1);
    }

    @Test
    void wrongPasswordAndUnknownEmailAreIndistinguishable() throws Exception {
        String email = uniqueEmail();
        register(email);

        MvcResult wrongPassword = login(email, "this is definitely wrong 123");
        MvcResult unknownEmail = login(uniqueEmail(), PASSWORD);

        assertThat(wrongPassword.getResponse().getStatus()).isEqualTo(401);
        assertThat(unknownEmail.getResponse().getStatus()).isEqualTo(401);
        assertThat((String) JsonPath.read(wrongPassword.getResponse().getContentAsString(), "$.code"))
                .isEqualTo("INVALID_CREDENTIALS");
        assertThat((String) JsonPath.read(wrongPassword.getResponse().getContentAsString(), "$.message"))
                .isEqualTo((String) JsonPath.read(unknownEmail.getResponse().getContentAsString(), "$.message"));
        assertThat(wrongPassword.getResponse().getHeader(HttpHeaders.SET_COOKIE)).isNull();
    }

    @Test
    void loginIgnoresAStaleOrGarbageBearerToken() throws Exception {
        String email = uniqueEmail();
        register(email);
        mvc.perform(postJson("/api/v1/auth/login", json("email", email, "password", PASSWORD))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer this.is.garbage"))
                .andExpect(status().isOk());
    }

    @Test
    void disabledAccountsCannotSignInOrRefresh() throws Exception {
        String email = uniqueEmail();
        MvcResult session = registerVerifyLogin(email);
        jdbc.update("update users set status = 'DISABLED' where email = ?", email);

        assertThat(login(email, PASSWORD).getResponse().getStatus()).isEqualTo(401);
        mvc.perform(refreshRequest(refreshToken(session))).andExpect(status().isUnauthorized());
    }

    // ------------------------------------------------- protected routes / tokens

    @Test
    void protectedRoutesRejectMissingAndInvalidTokens() throws Exception {
        mvc.perform(get("/api/v1/users/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        mvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer not.a.jwt"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        mvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, "Basic dXNlcjpwYXNz"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void validAccessTokenGrantsAccessAndTamperedOneDoesNot() throws Exception {
        String email = uniqueEmail();
        MvcResult session = registerVerifyLogin(email);

        mvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, bearer(session)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email));

        String token = accessToken(session);
        String tampered = token.substring(0, token.length() - 3) + (token.endsWith("AAA") ? "BBB" : "AAA");
        mvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + tampered))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void expiredAccessTokensAreRejectedImmediatelyWithNoClockSkew() throws Exception {
        String email = uniqueEmail();
        MvcResult session = registerVerifyLogin(email);
        Jwt real = jwtDecoder.decode(accessToken(session));

        // Same subject and session, signed with the real key, but expired one second ago.
        String expired = mint(real.getSubject(), real.getClaimAsString("sid"), Instant.now().minusSeconds(901), Instant.now().minusSeconds(1));
        mvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + expired))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));

        String stillValid = mint(real.getSubject(), real.getClaimAsString("sid"), Instant.now(), Instant.now().plusSeconds(60));
        mvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + stillValid))
                .andExpect(status().isOk());
    }

    @Test
    void unverifiedUsersAreBlockedFromParticipationActionsUntilTheyVerify() throws Exception {
        String email = uniqueEmail();
        register(email);
        MvcResult session = login(email, PASSWORD); // signing in is allowed
        assertThat(session.getResponse().getStatus()).isEqualTo(200);

        mvc.perform(get("/api/v1/test/verified-probe").header(HttpHeaders.AUTHORIZATION, bearer(session)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("EMAIL_NOT_VERIFIED"));

        verifyEmail(email);

        // Same access token works at once: the check reads the database, not a stale claim.
        mvc.perform(get("/api/v1/test/verified-probe").header(HttpHeaders.AUTHORIZATION, bearer(session)))
                .andExpect(status().isOk());
    }

    // ---------------------------------------------------------------- refresh

    @Test
    void refreshRotatesTheTokenAndIssuesANewAccessToken() throws Exception {
        MvcResult login = registerVerifyLogin(uniqueEmail());
        String first = refreshToken(login);

        MvcResult refreshed = mvc.perform(refreshRequest(first))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.user.email").isNotEmpty())
                .andReturn();
        String second = refreshToken(refreshed);

        assertThat(second).isNotEqualTo(first);
        assertThat(accessToken(refreshed)).isNotEqualTo(accessToken(login));
        mvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, bearer(refreshed)))
                .andExpect(status().isOk());

        // The new token keeps working (same session family).
        mvc.perform(refreshRequest(second)).andExpect(status().isOk());
    }

    @Test
    void replayingARotatedTokenAfterTheGracePeriodRevokesTheWholeSession() throws Exception {
        MvcResult login = registerVerifyLogin(uniqueEmail());
        String first = refreshToken(login);
        MvcResult refreshed = mvc.perform(refreshRequest(first)).andExpect(status().isOk()).andReturn();
        String second = refreshToken(refreshed);

        ageRotation(first, 60); // well past the reuse grace

        mvc.perform(refreshRequest(first)).andExpect(status().isUnauthorized());
        // The legitimate successor is dead too: someone had a copy of the old token.
        mvc.perform(refreshRequest(second)).andExpect(status().isUnauthorized());
    }

    @Test
    void aReplayInsideTheGracePeriodIsRejectedWithoutKillingTheSession() throws Exception {
        MvcResult login = registerVerifyLogin(uniqueEmail());
        String first = refreshToken(login);
        MvcResult refreshed = mvc.perform(refreshRequest(first)).andExpect(status().isOk()).andReturn();

        // A concurrent request from the same browser racing the rotation.
        mvc.perform(refreshRequest(first)).andExpect(status().isUnauthorized());
        mvc.perform(refreshRequest(refreshToken(refreshed))).andExpect(status().isOk());
    }

    @Test
    void expiredRefreshTokensAreRejected() throws Exception {
        MvcResult login = registerVerifyLogin(uniqueEmail());
        jdbc.update(
                "update refresh_tokens set expires_at = now() - interval '1 second' where token_hash = ?",
                TokenGenerator.hash(refreshToken(login)));
        mvc.perform(refreshRequest(refreshToken(login))).andExpect(status().isUnauthorized());
    }

    @Test
    void refreshWithoutACookieOrWithAnUnknownTokenIsUnauthorized() throws Exception {
        mvc.perform(post("/api/v1/auth/refresh")
                        .header("X-Wishmas-Client", "web"))
                .andExpect(status().isUnauthorized());
        mvc.perform(refreshRequest(TokenGenerator.newToken())).andExpect(status().isUnauthorized());
    }

    @Test
    void refreshAndLogoutRequireTheCsrfHeaderAndAnAllowedOrigin() throws Exception {
        MvcResult login = registerVerifyLogin(uniqueEmail());
        String token = refreshToken(login);
        Cookie cookie = new Cookie(COOKIE, token);

        // No custom header: a cross-site form post could look like this.
        mvc.perform(post("/api/v1/auth/refresh").cookie(cookie))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/auth/logout").cookie(cookie))
                .andExpect(status().isForbidden());
        // Header present but the request comes from another site.
        mvc.perform(refreshRequest(token).header("Origin", "https://evil.example")).andExpect(status().isForbidden());
        // Allowed origin passes.
        mvc.perform(refreshRequest(token).header("Origin", "http://localhost:5173")).andExpect(status().isOk());
    }

    // ----------------------------------------------------------------- logout

    @Test
    void logoutRevokesTheRefreshSessionAndClearsTheCookie() throws Exception {
        MvcResult login = registerVerifyLogin(uniqueEmail());
        String token = refreshToken(login);

        MvcResult logout = mvc.perform(logoutRequest(token)).andExpect(status().isNoContent()).andReturn();
        String cleared = logout.getResponse().getHeader(HttpHeaders.SET_COOKIE);
        assertThat(cleared).contains(COOKIE + "=").contains("Max-Age=0").contains("HttpOnly");

        mvc.perform(refreshRequest(token)).andExpect(status().isUnauthorized());
        assertThat(jdbc.queryForObject(
                        "select revoked_at is not null from refresh_tokens where token_hash = ?",
                        Boolean.class,
                        TokenGenerator.hash(token)))
                .isTrue();
    }

    @Test
    void logoutIsIdempotentAndWorksWithoutAnyCookie() throws Exception {
        mvc.perform(post("/api/v1/auth/logout")
                        .header("X-Wishmas-Client", "web"))
                .andExpect(status().isNoContent());
        MvcResult login = registerVerifyLogin(uniqueEmail());
        mvc.perform(logoutRequest(refreshToken(login))).andExpect(status().isNoContent());
        mvc.perform(logoutRequest(refreshToken(login))).andExpect(status().isNoContent());
    }

    @Test
    void logoutOnlyEndsThatSession() throws Exception {
        String email = uniqueEmail();
        register(email);
        verifyEmail(email);
        MvcResult laptop = login(email, PASSWORD);
        MvcResult phone = login(email, PASSWORD);

        mvc.perform(logoutRequest(refreshToken(laptop))).andExpect(status().isNoContent());

        mvc.perform(refreshRequest(refreshToken(laptop))).andExpect(status().isUnauthorized());
        mvc.perform(refreshRequest(refreshToken(phone))).andExpect(status().isOk());
    }

    // ----------------------------------------------------------------- helpers

    private String mint(String subject, String sid, Instant issuedAt, Instant expiresAt) {
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("wishmas")
                .subject(subject)
                .issuedAt(issuedAt)
                .expiresAt(expiresAt)
                .id(UUID.randomUUID().toString())
                .claim("sid", sid)
                .claim("roles", List.of("USER"))
                .build();
        return jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }
}
