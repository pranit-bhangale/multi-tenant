package com.pranit.tenant.security.internal.config;

import com.pranit.tenant.security.internal.filter.AuthRateLimitFilter;
import com.pranit.tenant.security.internal.filter.JwtAuthenticationFilter;
import com.pranit.tenant.security.internal.properties.CorsProperties;
import com.pranit.tenant.security.internal.properties.RateLimitProperties;
import com.pranit.tenant.security.internal.ratelimit.RateLimiterService;
import jakarta.servlet.Filter;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.authentication.logout.LogoutFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * Stateless Spring Security configuration encapsulated inside the {@code security} module,
 * including explicit cross-origin cookie CORS policy, {@code /api/auth/*} Redis rate limiting,
 * tenant header resolution, and RS256 JWT authentication in deterministic filter order:
 * {@code CorsFilter -> AuthRateLimitFilter -> TenantResolutionFilter -> JwtAuthenticationFilter}.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfiguration {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final Filter tenantResolutionFilter;
    private final RateLimiterService rateLimiterService;
    private final RateLimitProperties rateLimitProperties;
    private final CorsProperties corsProperties;
    private final HandlerExceptionResolver exceptionResolver;

    public SecurityConfiguration(
            final JwtAuthenticationFilter jwtAuthenticationFilter,
            @Qualifier("tenantResolutionFilter") final Filter tenantResolutionFilter,
            final RateLimiterService rateLimiterService,
            final RateLimitProperties rateLimitProperties,
            final CorsProperties corsProperties,
            @Qualifier("handlerExceptionResolver") final HandlerExceptionResolver exceptionResolver
    ) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
        this.tenantResolutionFilter = tenantResolutionFilter;
        this.rateLimiterService = rateLimiterService;
        this.rateLimitProperties = rateLimitProperties;
        this.corsProperties = corsProperties;
        this.exceptionResolver = exceptionResolver;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(final HttpSecurity http) {
        final AuthRateLimitFilter authRateLimitFilter = new AuthRateLimitFilter(
                rateLimiterService, rateLimitProperties, exceptionResolver
        );

        return http
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint((request, response, authException) ->
                                exceptionResolver.resolveException(
                                        request,
                                        response,
                                        null,
                                        authException != null
                                                ? authException
                                                : new InsufficientAuthenticationException("Authentication is required.")
                                ))
                        .accessDeniedHandler((request, response, accessDeniedException) ->
                                exceptionResolver.resolveException(
                                        request,
                                        response,
                                        null,
                                        accessDeniedException != null
                                                ? accessDeniedException
                                                : new AccessDeniedException("Access is denied.")
                                ))
                )
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers(
                                "/api/auth/login",
                                "/api/auth/register",
                                "/api/auth/refresh",
                                "/api/auth/logout",
                                "/api/tenants/register",
                                "/api/tenants/*/events",
                                "/swagger-ui/**",
                                "/v3/api-docs/**",
                                "/actuator/health",
                                "/actuator/info"
                        ).permitAll()
                        .anyRequest().authenticated())
                .addFilterAfter(authRateLimitFilter, CorsFilter.class)
                .addFilterAfter(tenantResolutionFilter, LogoutFilter.class)
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
                .build();
    }

    /**
     * Prevents Spring Boot from registering {@link JwtAuthenticationFilter} as a duplicate
     * outer Servlet filter outside {@link SecurityFilterChain}.
     */
    @Bean
    public FilterRegistrationBean<JwtAuthenticationFilter> disableJwtFilterAutoRegistration(
            final JwtAuthenticationFilter filter
    ) {
        final FilterRegistrationBean<JwtAuthenticationFilter> registration = new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }

    /**
     * Explicit CORS policy supporting cross-origin credentialed requests (HttpOnly cookies).
     * Rejects wildcard {@code *} origin entries when {@code allowCredentials = true}.
     */
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        if (corsProperties.allowCredentials() && corsProperties.allowedOrigins().contains("*")) {
            throw new IllegalStateException(
                    "security.cors.allowed-origins cannot contain '*' when allowCredentials is true.");
        }
        final CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(corsProperties.allowedOrigins());
        config.setAllowedMethods(corsProperties.allowedMethods());
        config.setAllowedHeaders(corsProperties.allowedHeaders());
        config.setExposedHeaders(corsProperties.exposedHeaders());
        config.setAllowCredentials(corsProperties.allowCredentials());
        config.setMaxAge(corsProperties.maxAgeSeconds());

        final UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    @Bean
    public AuthenticationManager authenticationManager(final AuthenticationConfiguration configuration) {
        return configuration.getAuthenticationManager();
    }
}
