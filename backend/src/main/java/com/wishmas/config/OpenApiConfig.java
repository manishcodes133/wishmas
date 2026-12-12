package com.wishmas.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.info.BuildProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI metadata. Swagger UI: {@code /swagger-ui.html}; JSON spec: {@code /v3/api-docs}.
 * Disabled in production unless {@code API_DOCS_ENABLED=true}.
 */
@Configuration(proxyBeanMethods = false)
public class OpenApiConfig {

    public static final String BEARER_SCHEME = "bearerAuth";

    @Bean
    OpenAPI wishmasOpenApi(ObjectProvider<BuildProperties> buildProperties) {
        String version = buildProperties.getIfAvailable() != null
                ? buildProperties.getIfAvailable().getVersion()
                : "dev";
        return new OpenAPI()
                .info(new Info()
                        .title("Wishmas API")
                        .version(version)
                        .description("Anonymous gifting and Secret Santa platform. All business endpoints are "
                                + "served under /api/v1. Errors use the ApiError schema."))
                // Declared now so feature modules can reference it; JWT auth arrives in the auth phase.
                .components(new Components().addSecuritySchemes(
                        BEARER_SCHEME,
                        new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")));
    }
}
