
package com.electronics.backend.config;

import com.electronics.backend.security.AuthRateLimitFilter;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.http.HttpMethod;

import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;

import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;

import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.csrf.CsrfTokenRequestHandler;
import org.springframework.security.web.csrf.XorCsrfTokenRequestAttributeHandler;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.security.web.util.matcher.RequestMatcher;

import org.springframework.util.StringUtils;

import org.springframework.web.filter.CorsFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;
import java.util.function.Supplier;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Value("${app.frontend-url}")
    private String frontendUrl;

    @Value("${app.security.browser-cookie.secure:true}")
    private boolean secureCookie;

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            JwtAuthenticationConverter jwtAuthenticationConverter,
            AuthRateLimitFilter authRateLimitFilter,
            CorsConfigurationSource corsConfigurationSource
    ) throws Exception {

        CookieCsrfTokenRepository csrfRepository =
                CookieCsrfTokenRepository.withHttpOnlyFalse();

        csrfRepository.setCookieName("XSRF-TOKEN");
        csrfRepository.setHeaderName("X-XSRF-TOKEN");
        csrfRepository.setCookiePath("/");

        csrfRepository.setCookieCustomizer(cookie -> cookie
                .secure(secureCookie)
                .sameSite("Lax")
        );

        RequestMatcher browserAuthCsrfMatcher = request -> {

            if (!"POST".equalsIgnoreCase(request.getMethod())) {
                return false;
            }

            String contextPath = request.getContextPath();
            String requestUri = request.getRequestURI();
            String path = requestUri.substring(contextPath.length());

            return path.equals("/api/auth/browser/login")
                    || path.equals("/api/auth/browser/refresh")
                    || path.equals("/api/auth/browser/logout");
        };

        http
                // CORS
                .cors(cors ->
                        cors.configurationSource(corsConfigurationSource)
                )

                .addFilterAfter(authRateLimitFilter, CorsFilter.class)

                // CSRF
                .csrf(csrf -> csrf
                        .csrfTokenRepository(csrfRepository)
                        .csrfTokenRequestHandler(
                                new SpaCsrfTokenRequestHandler()
                        )
                        .requireCsrfProtectionMatcher(
                                browserAuthCsrfMatcher
                        )
                )

                // Security response headers
                .headers(headers -> headers
                        .contentTypeOptions(Customizer.withDefaults())

                        .frameOptions(frame ->
                                frame.deny()
                        )

                        .referrerPolicy(referrer ->
                                referrer.policy(
                                        ReferrerPolicyHeaderWriter.ReferrerPolicy
                                                .STRICT_ORIGIN_WHEN_CROSS_ORIGIN
                                )
                        )

                        .contentSecurityPolicy(csp ->
                                csp.policyDirectives(
                                        "default-src 'none'; "
                                                + "frame-ancestors 'none'; "
                                                + "base-uri 'none'; "
                                                + "form-action 'none'"
                                )
                        )

                        .httpStrictTransportSecurity(hsts -> hsts
                                .includeSubDomains(true)
                                .maxAgeInSeconds(31536000)
                        )
                )

                // Stateless authentication
                .sessionManagement(session ->
                        session.sessionCreationPolicy(
                                SessionCreationPolicy.STATELESS
                        )
                )

                // Authorization
                .authorizeHttpRequests(auth -> auth

                        .requestMatchers(
                                HttpMethod.OPTIONS,
                                "/**"
                        ).permitAll()

                        // Public registration, verification and authentication
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/users/register",
                                "/api/users/verify-email",
                                "/api/users/resend-verification-otp",
                                "/api/users/forgot-password",
                                "/api/users/reset-password",

                                "/api/auth/login",
                                "/api/auth/logout",
                                "/api/auth/refresh",

                                "/api/auth/google",
                                "/api/auth/passkeys/options",
                                "/api/auth/passkeys/verify"
                        ).permitAll()

                        // Browser CSRF token endpoint
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/auth/browser/csrf"
                        ).permitAll()

                        // Browser authentication
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/auth/browser/login",
                                "/api/auth/browser/refresh",
                                "/api/auth/browser/logout"
                        ).permitAll()

                        // Public SSLCommerz callbacks
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/payments/sslcommerz/success",
                                "/api/payments/sslcommerz/fail",
                                "/api/payments/sslcommerz/cancel",
                                "/api/payments/sslcommerz/ipn"
                        ).permitAll()

                        // Public homepage content and uploaded images
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/homepage",
                                "/uploads/homepage/**",
                                "/uploads/profile/**",
                                "/uploads/marketplace/**"
                        ).permitAll()

                        // Public AI shopping assistant
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/chatbot"
                        ).permitAll()

                        // Public user profiles
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/users/public/**"
                        ).permitAll()

                        // Public catalog GET
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/categories/**",
                                "/api/brands/**",
                                "/api/products/**"
                        ).permitAll()

                        // Public Marketplace discovery
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/marketplace/categories",
                                "/api/marketplace/feed",
                                "/api/marketplace/listings/**",
                                "/api/marketplace/sellers/**"
                        ).permitAll()

                        // WebSocket handshake
                        .requestMatchers("/ws/notifications").permitAll()

                        // Everything else requires authentication
                        .anyRequest().authenticated()
                )

                // JWT authentication
                .oauth2ResourceServer(oauth2 ->
                        oauth2.jwt(jwt ->
                                jwt.jwtAuthenticationConverter(
                                        jwtAuthenticationConverter
                                )
                        )
                )

                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable);

        return http.build();
    }

    @Bean
    public FilterRegistrationBean<AuthRateLimitFilter>
    authRateLimitFilterRegistration(
            AuthRateLimitFilter authRateLimitFilter
    ) {

        FilterRegistrationBean<AuthRateLimitFilter> registration =
                new FilterRegistrationBean<>();

        registration.setFilter(authRateLimitFilter);
        registration.setEnabled(false);

        return registration;
    }

    // Single CORS configuration
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {

        CorsConfiguration configuration = new CorsConfiguration();

        // Existing configured frontend origin
        configuration.setAllowedOrigins(
                List.of(frontendUrl)
        );

        // Local Flutter Web development origins
        configuration.setAllowedOriginPatterns(
                List.of(
                        "http://localhost:*",
                        "http://127.0.0.1:*"
                )
        );

        configuration.setAllowedMethods(
                List.of(
                        "GET",
                        "POST",
                        "PUT",
                        "PATCH",
                        "DELETE",
                        "OPTIONS"
                )
        );

        configuration.setAllowedHeaders(
                List.of(
                        "Authorization",
                        "Content-Type",
                        "Accept",
                        "Origin",
                        "X-Requested-With",
                        "X-XSRF-TOKEN",
                        "Idempotency-Key"
                )
        );

        configuration.setAllowCredentials(true);
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source =
                new UrlBasedCorsConfigurationSource();

        source.registerCorsConfiguration(
                "/api/**",
                configuration
        );

        return source;
    }

    /**
     * SPA CSRF request handler.
     */
    private static final class SpaCsrfTokenRequestHandler
            implements CsrfTokenRequestHandler {

        private final CsrfTokenRequestHandler plain =
                new CsrfTokenRequestAttributeHandler();

        private final CsrfTokenRequestHandler xor =
                new XorCsrfTokenRequestAttributeHandler();

        @Override
        public void handle(
                HttpServletRequest request,
                HttpServletResponse response,
                Supplier<CsrfToken> csrfToken
        ) {

            this.xor.handle(request, response, csrfToken);

            // Force deferred token generation
            csrfToken.get();
        }

        @Override
        public String resolveCsrfTokenValue(
                HttpServletRequest request,
                CsrfToken csrfToken
        ) {

            String headerValue =
                    request.getHeader(csrfToken.getHeaderName());

            return (StringUtils.hasText(headerValue)
                    ? this.plain
                    : this.xor
            ).resolveCsrfTokenValue(request, csrfToken);
        }
    }
}
