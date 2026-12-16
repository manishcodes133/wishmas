package com.wishmas.config;

import java.util.Map;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.DelegatingPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/** Password hashing and background scheduling. */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
public class SecurityBeansConfig {

    /** BCrypt cost factor. 12 is roughly 250 ms per hash on current server CPUs. */
    static final int BCRYPT_STRENGTH = 12;

    /**
     * BCrypt (cost 12) behind a {@link DelegatingPasswordEncoder}: hashes are stored as
     * {@code {bcrypt}$2a$12$...}, so the algorithm or cost can be changed later and old hashes
     * keep verifying.
     */
    @Bean
    PasswordEncoder passwordEncoder() {
        return new DelegatingPasswordEncoder("bcrypt", Map.of("bcrypt", new BCryptPasswordEncoder(BCRYPT_STRENGTH)));
    }
}
