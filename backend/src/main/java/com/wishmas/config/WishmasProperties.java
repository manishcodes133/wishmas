package com.wishmas.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** Application-specific settings bound from the {@code wishmas.*} namespace. */
@Validated
@ConfigurationProperties(prefix = "wishmas")
public record WishmasProperties(@NotBlank String environment, Cors cors) {

    /**
     * @param allowedOrigins exact origins allowed to call the API from a browser (comma-separated in
     *     the environment variable). Wildcards are intentionally not supported because credentials
     *     will be allowed once authentication is introduced.
     */
    public record Cors(@NotEmpty List<String> allowedOrigins) {}
}
