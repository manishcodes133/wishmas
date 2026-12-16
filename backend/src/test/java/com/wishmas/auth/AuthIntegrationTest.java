package com.wishmas.auth;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.wishmas.TestcontainersConfiguration;
import jakarta.servlet.http.Cookie;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Base for authentication integration tests. Real PostgreSQL and Redis (Testcontainers), the full
 * security filter chain, and a capturing mailer. Every test uses its own e-mail address, so tests
 * share one context and database without interfering.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({TestcontainersConfiguration.class, AuthIntegrationTest.MailTestConfig.class})
public abstract class AuthIntegrationTest {

    protected static final String PASSWORD = "correct horse battery staple 42";
    protected static final String COOKIE = "wishmas_refresh";

    @TestConfiguration(proxyBeanMethods = false)
    static class MailTestConfig {
        @Bean
        @Primary
        CapturingAuthMailer capturingAuthMailer() {
            return new CapturingAuthMailer();
        }
    }

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected JdbcTemplate jdbc;

    @Autowired
    protected CapturingAuthMailer mailer;

    protected static String uniqueEmail() {
        return "user-" + UUID.randomUUID() + "@example.com";
    }

    protected static String json(String... keyValues) {
        StringBuilder sb = new StringBuilder("{");
        for (int i = 0; i < keyValues.length; i += 2) {
            if (i > 0) sb.append(',');
            String value = keyValues[i + 1];
            sb.append('"').append(keyValues[i]).append("\":");
            if (value == null || value.equals("true") || value.equals("false")) {
                sb.append(value);
            } else {
                sb.append('"').append(value.replace("\\", "\\\\").replace("\"", "\\\"")).append('"');
            }
        }
        return sb.append('}').toString();
    }

    protected MockHttpServletRequestBuilder postJson(String path, String body) {
        return post(path).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    protected static String registerBody(String email, String password) {
        return json(
                "fullName", "Test User",
                "email", email,
                "password", password,
                "confirmPassword", password,
                "acceptTerms", "true");
    }

    protected void register(String email) throws Exception {
        mvc.perform(postJson("/api/v1/auth/register", registerBody(email, PASSWORD))).andExpect(status().isCreated());
    }

    protected void verifyEmail(String email) throws Exception {
        String token = mailer.last(email, "VERIFY").token();
        mvc.perform(postJson("/api/v1/auth/verify-email", json("token", token))).andExpect(status().isOk());
    }

    protected MvcResult login(String email, String password) throws Exception {
        return mvc.perform(postJson("/api/v1/auth/login", json("email", email, "password", password))).andReturn();
    }

    /** Registers and verifies an account, then signs in. */
    protected MvcResult registerVerifyLogin(String email) throws Exception {
        register(email);
        verifyEmail(email);
        MvcResult result = login(email, PASSWORD);
        if (result.getResponse().getStatus() != 200) {
            throw new AssertionError("Login failed: " + result.getResponse().getContentAsString());
        }
        return result;
    }

    protected static String accessToken(MvcResult result) throws Exception {
        return JsonPath.read(result.getResponse().getContentAsString(), "$.accessToken");
    }

    protected static String bearer(MvcResult result) throws Exception {
        return "Bearer " + accessToken(result);
    }

    /** Raw refresh-token value from the Set-Cookie header. */
    protected static String refreshToken(MvcResult result) {
        String header = result.getResponse().getHeader(HttpHeaders.SET_COOKIE);
        Matcher matcher = Pattern.compile(COOKIE + "=([^;]*)").matcher(header == null ? "" : header);
        if (!matcher.find() || matcher.group(1).isEmpty()) {
            throw new AssertionError("No refresh cookie in response: " + header);
        }
        return matcher.group(1);
    }

    protected MockHttpServletRequestBuilder refreshRequest(String refreshToken) {
        return post("/api/v1/auth/refresh")
                .cookie(new Cookie(COOKIE, refreshToken))
                .header("X-Wishmas-Client", "web");
    }

    protected MockHttpServletRequestBuilder logoutRequest(String refreshToken) {
        return post("/api/v1/auth/logout")
                .cookie(new Cookie(COOKIE, refreshToken))
                .header("X-Wishmas-Client", "web");
    }

    /** Pretends the token was rotated {@code secondsAgo} seconds ago (to step past the reuse grace). */
    protected void ageRotation(String rawRefreshToken, int secondsAgo) {
        jdbc.update(
                "update refresh_tokens set rotated_at = now() - make_interval(secs => ?) where token_hash = ?",
                secondsAgo,
                TokenGenerator.hash(rawRefreshToken));
    }
}
