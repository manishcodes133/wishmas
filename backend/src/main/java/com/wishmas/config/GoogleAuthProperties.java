package com.wishmas.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * "Sign in with Google" settings bound from {@code wishmas.auth.google.*}. The client ID is public
 * (it is shown to browsers); leaving it empty turns the feature off and hides the button.
 */
@ConfigurationProperties(prefix = "wishmas.auth.google")
public record GoogleAuthProperties(
        @DefaultValue("") String clientId,
        @DefaultValue("https://www.googleapis.com/oauth2/v3/certs") String jwkSetUri) {

    public boolean enabled() {
        return clientId != null && !clientId.isBlank();
    }
}
