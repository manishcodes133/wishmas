package com.wishmas.common.system;

import com.wishmas.config.GoogleAuthProperties;
import com.wishmas.config.WishmasProperties;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Clock;
import java.time.Instant;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.info.BuildProperties;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public, non-sensitive service metadata. Used by the frontend to verify connectivity. Liveness
 * and readiness (including DB and Redis) are served by Actuator at {@code /actuator/health}.
 */
@RestController
@RequestMapping("/api/v1/system")
@Tag(name = "System", description = "Service metadata and connectivity checks")
public class SystemController {

    private final WishmasProperties properties;
    private final ObjectProvider<BuildProperties> buildProperties;
    private final Clock clock;
    private final GoogleAuthProperties google;

    public SystemController(
            WishmasProperties properties,
            ObjectProvider<BuildProperties> buildProperties,
            Clock clock,
            GoogleAuthProperties google) {
        this.properties = properties;
        this.google = google;
        this.buildProperties = buildProperties;
        this.clock = clock;
    }

    @GetMapping("/info")
    @Operation(summary = "Service information", description = "Public. Returns name, version, environment and server time.")
    public SystemInfoResponse info() {
        BuildProperties build = buildProperties.getIfAvailable();
        return new SystemInfoResponse(
                "wishmas-backend",
                build != null ? build.getVersion() : "dev",
                properties.environment(),
                Instant.now(clock));
    }

    @GetMapping("/auth-config")
    @Operation(summary = "Public sign-in options", description = "Public. The Google client ID is null when Sign in with Google is off.")
    public AuthConfigResponse authConfig() {
        return new AuthConfigResponse(google.enabled() ? google.clientId().trim() : null);
    }

    public record AuthConfigResponse(String googleClientId) {}

    public record SystemInfoResponse(String name, String version, String environment, Instant serverTime) {}
}
