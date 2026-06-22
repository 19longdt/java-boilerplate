package com.company.boilerplate.config.web;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Spring Security configuration.
 *
 * <p>Two authentication methods accepted on all {@code /api/**} endpoints:
 * <ul>
 *   <li>{@code X-Internal-Token} header — service-to-service calls bypass JWT
 *       (see {@link InternalApiKeyFilter}).
 *   <li>{@code Authorization: Bearer} — standard JWT for external clients.
 * </ul>
 *
 * <p>When {@code app.security.enabled=false}, all requests are permitted without authentication
 * (intended for environments without a running identity provider).
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Value("${app.security.internal-api-key:}")
    private String internalApiKey;

    /**
     * Secured filter chain — JWT resource server + internal API key bypass, stateless sessions.
     *
     * @param http Spring Security {@link HttpSecurity} DSL
     * @return configured filter chain
     * @throws Exception if the DSL build fails
     */
    @Bean
    @ConditionalOnProperty(name = "app.security.enabled", havingValue = "true", matchIfMissing = true)
    public SecurityFilterChain securedFilterChain(HttpSecurity http) throws Exception {
        return http.addFilterBefore(new InternalApiKeyFilter(internalApiKey), BearerTokenAuthenticationFilter.class)
                .authorizeHttpRequests(auth -> auth.requestMatchers("/actuator/health", "/actuator/info")
                        .permitAll()
                        .anyRequest()
                        .authenticated())
                .oauth2ResourceServer(oauth2 -> oauth2.jwt(Customizer.withDefaults()))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .build();
    }

    /**
     * Open filter chain — permit-all when security is disabled.
     *
     * @param http Spring Security {@link HttpSecurity} DSL
     * @return open filter chain
     * @throws Exception if the DSL build fails
     */
    @Bean
    @ConditionalOnProperty(name = "app.security.enabled", havingValue = "false")
    public SecurityFilterChain openFilterChain(HttpSecurity http) throws Exception {
        return http.authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
                .csrf(AbstractHttpConfigurer::disable)
                .build();
    }
}
