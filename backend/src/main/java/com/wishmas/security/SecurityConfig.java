package com.wishmas.security;

import com.wishmas.auth.CookieRequestGuard;
import com.wishmas.config.WishmasProperties;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.security.web.header.writers.DelegatingRequestMatcherHeaderWriter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;
import org.springframework.security.web.header.writers.StaticHeadersWriter;
import org.springframework.security.web.util.matcher.NegatedRequestMatcher;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * HTTP security.
 *
 * <ul>
 *   <li>Stateless: no HTTP session. Requests authenticate with a short-lived signed bearer JWT.
 *   <li>Deny by default: only the explicitly public endpoints below are reachable anonymously.
 *   <li>Spring's session-style CSRF filter is disabled because nothing authenticates from a
 *       cookie, with one exception: the refresh cookie, which is only accepted by
 *       {@code /auth/refresh} and {@code /auth/logout}. Those endpoints are protected explicitly
 *       (SameSite=Strict, a required custom header, and an Origin allow-list check; see
 *       {@code CookieRequestGuard}).
 *   <li>The public auth endpoints never evaluate a bearer token, so a stale or expired token sent
 *       by a client cannot break login, refresh, logout or password recovery.
 *   <li>401/403 responses use the standard {@code ApiError} body.
 *   <li>API responses carry a CSP that forbids everything ({@code default-src 'none'}): they are data,
 *       never pages. Swagger UI (off in production) is exempt so it can render in development.
 *   <li>When {@code management.server.port} is set (production), actuator endpoints are open only on
 *       that port, which is never published outside the private network. On the public port only
 *       {@code /actuator/health} (no details) and {@code /actuator/info} stay public.
 * </ul>
 */
@Configuration(proxyBeanMethods = false)
public class SecurityConfig {

    static final String[] PUBLIC_GET_ENDPOINTS = {
        "/api/v1/system/**",
        "/actuator/health",
        "/actuator/health/**",
        "/actuator/info",
        "/v3/api-docs",
        "/v3/api-docs/**",
        "/swagger-ui.html",
        "/swagger-ui/**",
    };

    /** POST endpoints reachable without an access token. */
    static final String[] PUBLIC_AUTH_POST_ENDPOINTS = {
        "/api/v1/auth/register",
        "/api/v1/auth/login",
        "/api/v1/auth/google",
        "/api/v1/auth/refresh",
        "/api/v1/auth/logout",
        "/api/v1/auth/verify-email",
        "/api/v1/auth/resend-verification",
        "/api/v1/auth/forgot-password",
        "/api/v1/auth/reset-password",
        "/api/v1/auth/reset-password/validate",
    };

    /**
     * Invitation preview: the unguessable token in the path is the credential, so the page can show
     * the organization before the visitor signs in. It never evaluates a bearer token, so a stale
     * one cannot break it; accept/decline are separate, authenticated paths.
     */
    static final String PUBLIC_INVITATION_PREVIEW = "/api/v1/invitations/*";

    static final String WEBSOCKET_ENDPOINT = "/ws";

    static final String API_CSP = "default-src 'none'; frame-ancestors 'none'; base-uri 'none'; form-action 'none'";
    static final String PERMISSIONS_POLICY = "camera=(), microphone=(), geolocation=(), payment=(), usb=(), interest-cohort=()";

    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            RestAuthenticationEntryPoint authenticationEntryPoint,
            RestAccessDeniedHandler accessDeniedHandler,
            @Value("${management.server.port:-1}") int managementPort)
            throws Exception {
        // Requests that arrived on the private management port (production only; -1 disables it).
        RequestMatcher managementPortRequest = (HttpServletRequest request) -> managementPort > 0 && request.getLocalPort() == managementPort;
        RequestMatcher swaggerUi = new OrRequestMatcher(
                PathPatternRequestMatcher.pathPattern("/swagger-ui/**"), PathPatternRequestMatcher.pathPattern("/swagger-ui.html"));
        DefaultBearerTokenResolver defaultResolver = new DefaultBearerTokenResolver();
        OrRequestMatcher publicAuthPaths = new OrRequestMatcher(Arrays.stream(PUBLIC_AUTH_POST_ENDPOINTS)
                .map(path -> (RequestMatcher) PathPatternRequestMatcher.pathPattern(HttpMethod.POST, path))
                .toList());
        RequestMatcher invitationPreview = PathPatternRequestMatcher.pathPattern(HttpMethod.GET, PUBLIC_INVITATION_PREVIEW);
        RequestMatcher websocket = PathPatternRequestMatcher.pathPattern(HttpMethod.GET, WEBSOCKET_ENDPOINT);
        BearerTokenResolver bearerTokenResolver = request ->
                publicAuthPaths.matches(request) || invitationPreview.matches(request) || websocket.matches(request)
                        ? null
                        : defaultResolver.resolve(request);

        http.csrf(AbstractHttpConfigurer::disable)
                .cors(Customizer.withDefaults())
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .headers(headers -> headers
                        .frameOptions(frame -> frame.deny())
                        .referrerPolicy(referrer -> referrer.policy(ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN))
                        // Sent only on HTTPS requests (behind the proxy: X-Forwarded-Proto=https).
                        .httpStrictTransportSecurity(hsts -> hsts.includeSubDomains(true).maxAgeInSeconds(31_536_000))
                        .addHeaderWriter(new DelegatingRequestMatcherHeaderWriter(
                                new NegatedRequestMatcher(swaggerUi), new StaticHeadersWriter("Content-Security-Policy", API_CSP)))
                        .addHeaderWriter(new StaticHeadersWriter("Permissions-Policy", PERMISSIONS_POLICY)))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(managementPortRequest).permitAll()
                        .requestMatchers("/actuator/**").access((authentication, context) ->
                                new org.springframework.security.authorization.AuthorizationDecision(isPublicActuator(context.getRequest())))
                        .requestMatchers(HttpMethod.GET, PUBLIC_GET_ENDPOINTS).permitAll()
                        .requestMatchers(HttpMethod.POST, PUBLIC_AUTH_POST_ENDPOINTS).permitAll()
                        .requestMatchers(HttpMethod.GET, PUBLIC_INVITATION_PREVIEW).permitAll()
                        // WebSocket handshake: authenticated on the STOMP CONNECT frame (StompAuthChannelInterceptor).
                        .requestMatchers(HttpMethod.GET, WEBSOCKET_ENDPOINT).permitAll()
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers("/error").permitAll()
                        .anyRequest().authenticated())
                .oauth2ResourceServer(oauth -> oauth
                        .bearerTokenResolver(bearerTokenResolver)
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler)
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter())))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler));
        return http.build();
    }

    /** On the public port only health (no details) and info are reachable; every other actuator path is refused. */
    private static boolean isPublicActuator(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        return HttpMethod.GET.matches(request.getMethod())
                && (path.equals("/actuator/health") || path.startsWith("/actuator/health/") || path.equals("/actuator/info"));
    }

    private static JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtGrantedAuthoritiesConverter authorities = new JwtGrantedAuthoritiesConverter();
        authorities.setAuthoritiesClaimName(CurrentUser.ROLES_CLAIM);
        authorities.setAuthorityPrefix("ROLE_");
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(authorities);
        return converter;
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource(WishmasProperties properties) {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(properties.cors().allowedOrigins());
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of(
                HttpHeaders.AUTHORIZATION, HttpHeaders.CONTENT_TYPE, "X-Request-Id", CookieRequestGuard.CLIENT_HEADER));
        config.setExposedHeaders(List.of("X-Request-Id"));
        config.setAllowCredentials(true);
        config.setMaxAge(Duration.ofHours(1));

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}
