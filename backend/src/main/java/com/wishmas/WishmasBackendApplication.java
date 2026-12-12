package com.wishmas;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;

/**
 * Wishmas modular monolith entry point. Each top-level package under {@code com.wishmas} is a
 * business module; see docs/ARCHITECTURE.md.
 *
 * <p>The default in-memory user (and its generated password) is disabled: Wishmas users are
 * persisted and authenticated by the {@code auth} module.
 */
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
@ConfigurationPropertiesScan
public class WishmasBackendApplication {

    public static void main(String[] args) {
        SpringApplication.run(WishmasBackendApplication.class, args);
    }
}
