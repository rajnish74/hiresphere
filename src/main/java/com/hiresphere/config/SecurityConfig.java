
package com.hiresphere.config;

import com.hiresphere.user.service.TokenVersionService;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import lombok.RequiredArgsConstructor;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@EnableConfigurationProperties({
        JwtProperties.class,
        LoginProperties.class,
        AuthTokenProperties.class
})
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtProperties props;
    private final RestAuthenticationEntryPoint authenticationEntryPoint;
    private final RestAccessDeniedHandler accessDeniedHandler;

    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            @Value("${app.security.public-metrics:false}") boolean publicMetrics,
            @Value("${app.security.metrics-token:}") String metricsToken
    ) throws Exception {

        http
                .cors(Customizer.withDefaults())

                .csrf(csrf -> csrf.disable())

                .headers(headers -> headers
                        .referrerPolicy(r -> r.policy(
                                ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER
                        ))
                        .httpStrictTransportSecurity(hsts -> hsts
                                .includeSubDomains(true)
                                .maxAgeInSeconds(31536000)
                        )
                )

                .addFilterBefore(
                        new MetricsAccessFilter(metricsToken),
                        AuthorizationFilter.class
                )

                .sessionManagement(s ->
                        s.sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                )

                .authorizeHttpRequests(auth -> {

                    // Metrics access configuration
                    if (publicMetrics) {

                        auth.requestMatchers(
                                "/actuator/prometheus",
                                "/actuator/metrics",
                                "/actuator/metrics/**"
                        ).permitAll();

                    } else {

                        auth.requestMatchers(
                                "/actuator/prometheus",
                                "/actuator/metrics",
                                "/actuator/metrics/**"
                        ).hasAnyRole("ADMIN", "METRICS");
                    }

                    auth
                            // Public authentication endpoints
                            .requestMatchers(
                                    "/api/v1/auth/register",
                                    "/api/v1/auth/login",
                                    "/api/v1/auth/mfa/verify-login",
                                    "/api/v1/auth/refresh",
                                    "/api/v1/auth/logout",
                                    "/api/v1/auth/verify-email",
                                    "/api/v1/auth/forgot-password",
                                    "/api/v1/auth/reset-password",
                                    "/api/v1/auth/oauth/**",
                                    "/api/v1/webhooks/razorpay"
                            ).permitAll()

                            // Public actuator health and API documentation
                            .requestMatchers(
                                    "/actuator/health",
                                    "/actuator/health/**",
                                    "/v3/api-docs",
                                    "/v3/api-docs/**",
                                    "/swagger-ui.html",
                                    "/swagger-ui/**",
                                    "/webjars/**"
                            ).permitAll()

                            // Public job listing APIs
                            .requestMatchers(
                                    HttpMethod.GET,
                                    "/api/v1/jobs",
                                    "/api/v1/jobs/**"
                            ).permitAll()

                            // Public notification stream
                            .requestMatchers(
                                    HttpMethod.GET,
                                    "/api/v1/notifications/stream"
                            ).permitAll()

                            // Public interview room events
                            .requestMatchers(
                                    HttpMethod.GET,
                                    "/api/v1/interview-rooms/*/events"
                            ).permitAll()

                            // Public APIs
                            .requestMatchers(
                                    HttpMethod.GET,
                                    "/api/v1/public/**"
                            ).permitAll()
                            .requestMatchers("/api/v1/external/**").permitAll()

                            .requestMatchers(HttpMethod.POST, "/api/v1/public/analytics/track").permitAll()
                            .requestMatchers(HttpMethod.POST, "/api/v1/public/outreach/reply/**").permitAll()



                            .requestMatchers(
                                    HttpMethod.POST,
                                    "/api/v1/public/references/*"
                            ).permitAll()

                            // All remaining endpoints require authentication
                            .anyRequest().authenticated();
                })

                .exceptionHandling(e -> e
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler)
                )

                .oauth2ResourceServer(oauth -> oauth
                        .jwt(jwt ->
                                jwt.jwtAuthenticationConverter(
                                        jwtAuthenticationConverter()
                                )
                        )
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler)
                );

        return http.build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    JwtEncoder jwtEncoder() {
        return new NimbusJwtEncoder(new ImmutableSecret<>(secretKey()));
    }

    @Bean
    JwtDecoder jwtDecoder(TokenVersionService tokenVersionService) {

        NimbusJwtDecoder decoder = NimbusJwtDecoder
                .withSecretKey(secretKey())
                .macAlgorithm(MacAlgorithm.HS256)
                .build();

        decoder.setJwtValidator(
                new DelegatingOAuth2TokenValidator<>(
                        JwtValidators.createDefaultWithIssuer(props.issuer()),
                        new TokenVersionValidator(tokenVersionService)
                )
        );

        return decoder;
    }

    private SecretKey secretKey() {
        return new SecretKeySpec(
                props.secret().getBytes(StandardCharsets.UTF_8),
                "HmacSHA256"
        );
    }

    private JwtAuthenticationConverter jwtAuthenticationConverter() {

        JwtGrantedAuthoritiesConverter granted =
                new JwtGrantedAuthoritiesConverter();

        granted.setAuthoritiesClaimName("role");
        granted.setAuthorityPrefix("ROLE_");

        JwtAuthenticationConverter converter =
                new JwtAuthenticationConverter();

        converter.setJwtGrantedAuthoritiesConverter(granted);

        return converter;
    }
}
