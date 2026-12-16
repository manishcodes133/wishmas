package com.wishmas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Verifies the Phase 01 foundation against real PostgreSQL and Redis containers. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class WishmasBackendApplicationTests {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void flywayAppliesBaselineMigration() {
        List<String> applied = jdbc.queryForList(
                "select version from flyway_schema_history where success order by installed_rank", String.class);
        assertThat(applied).contains("1");
        Integer fn = jdbc.queryForObject(
                "select count(*) from pg_proc where proname = 'set_updated_at'", Integer.class);
        assertThat(fn).isEqualTo(1);
    }

    @Test
    void healthIsUpIncludingDatabaseAndRedis() throws Exception {
        mvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components.db.status").value("UP"))
                .andExpect(jsonPath("$.components.redis.status").value("UP"));
    }

    @Test
    void livenessAndReadinessProbesArePublic() throws Exception {
        mvc.perform(get("/actuator/health/liveness")).andExpect(status().isOk());
        mvc.perform(get("/actuator/health/readiness")).andExpect(status().isOk());
    }

    @Test
    void systemInfoIsPublic() throws Exception {
        mvc.perform(get("/api/v1/system/info"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("wishmas-backend"))
                .andExpect(jsonPath("$.environment").isNotEmpty())
                .andExpect(jsonPath("$.serverTime").isNotEmpty());
    }

    @Test
    void openApiSpecAndSwaggerUiAreServed() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("Wishmas API"))
                .andExpect(jsonPath("$.paths['/api/v1/system/info']").exists());
        mvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
    }

    @Test
    void unknownEndpointsAreDeniedByDefaultWithApiError() throws Exception {
        mvc.perform(get("/api/v1/organizations"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().exists("X-Request-Id"))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
                .andExpect(jsonPath("$.path").value("/api/v1/organizations"))
                .andExpect(jsonPath("$.requestId").isNotEmpty());
    }

    @Test
    void websocketHandshakeIsAuthenticatedOnStompConnectNotHttp() throws Exception {
        // The handshake carries no credential; a plain (non-upgrade) GET is rejected by the WebSocket handler.
        mvc.perform(get("/ws")).andExpect(status().isBadRequest());
    }

    @Test
    void corsAllowsConfiguredOriginOnly() throws Exception {
        mvc.perform(options("/api/v1/system/info")
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));

        mvc.perform(options("/api/v1/system/info")
                        .header("Origin", "https://evil.example")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isForbidden());
    }

    @Test
    void wellFormedRequestIdIsEchoedAndUnsafeOneIsReplaced() throws Exception {
        mvc.perform(get("/api/v1/system/info").header("X-Request-Id", "abc12345-trace"))
                .andExpect(header().string("X-Request-Id", "abc12345-trace"));

        String replaced = mvc.perform(get("/api/v1/system/info").header("X-Request-Id", "bad\nvalue"))
                .andReturn().getResponse().getHeader("X-Request-Id");
        assertThat(replaced).isNotEqualTo("bad\nvalue").matches("[0-9a-f-]{36}");
    }

    @Test
    void securityHeadersArePresent() throws Exception {
        mvc.perform(get("/api/v1/system/info"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().stringValues("Referrer-Policy", hasItem("strict-origin-when-cross-origin")));
    }
}
