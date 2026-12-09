package com.electronics.backend.security;

import com.electronics.backend.service.AuthRateLimitService;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class AuthRateLimitFilter extends OncePerRequestFilter {

    private static final String LOGIN = "/api/auth/login";
    private static final String GOOGLE_LOGIN = "/api/auth/google";

    private static final String BROWSER_LOGIN =
            "/api/auth/browser/login";

    private static final String BROWSER_REFRESH =
            "/api/auth/browser/refresh";
    private static final String REGISTER = "/api/users/register";
    private static final String VERIFY_OTP = "/api/users/verify-email";
    private static final String RESEND_OTP =
            "/api/users/resend-verification-otp";

    private static final String FORGOT_PASSWORD =
            "/api/users/forgot-password";

    private static final String RESET_PASSWORD =
            "/api/users/reset-password";
    private static final String SHOPPING_CHATBOT = "/api/chatbot";

    private final AuthRateLimitService rateLimitService;

    public AuthRateLimitFilter(
            AuthRateLimitService rateLimitService
    ) {
        this.rateLimitService = rateLimitService;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {

        // Only protect POST requests.
        if (!HttpMethod.POST.matches(request.getMethod())) {
            filterChain.doFilter(request, response);
            return;
        }

        String path = request.getServletPath();

        RateLimitPolicy policy = getPolicy(path);

        // No rate-limit policy for this endpoint.
        if (policy == null) {
            filterChain.doFilter(request, response);
            return;
        }

        String clientIp = request.getRemoteAddr();

        if (clientIp == null || clientIp.isBlank()) {
            response.sendError(
                    HttpServletResponse.SC_FORBIDDEN,
                    "Unable to identify client"
            );
            return;
        }

        String identifier =
                "AUTH_RATE_LIMIT:v1:"
                + policy.endpoint()
                + ":"
                + clientIp;

        boolean allowed = rateLimitService.allowRequest(
                identifier,
                policy.maxAttempts(),
                policy.window(),
                policy.lockDuration()
        );

        if (!allowed) {
            response.setHeader(
                    "Retry-After",
                    String.valueOf(policy.lockDuration().toSeconds())
            );

            response.sendError(
                    429,
                    "Too many requests. Please try again later."
            );
            return;
        }

        filterChain.doFilter(request, response);
    }

    private RateLimitPolicy getPolicy(String path) {

        return switch (path) {

            // Login: 10 requests per 15 minutes.
            case LOGIN -> new RateLimitPolicy(
                    "LOGIN",
                    10,
                    Duration.ofMinutes(15),
                    Duration.ofMinutes(15)
            );

            // Google login: 10 requests per 15 minutes.
            case GOOGLE_LOGIN -> new RateLimitPolicy(
                    "GOOGLE_LOGIN",
                    10,
                    Duration.ofMinutes(15),
                    Duration.ofMinutes(15)
            );

            // Browser login: 10 requests per 15 minutes.
            case BROWSER_LOGIN -> new RateLimitPolicy(
                    "BROWSER_LOGIN",
                    10,
                    Duration.ofMinutes(15),
                    Duration.ofMinutes(15)
            );

            // Browser refresh: 10 requests per 15 minutes.
            case BROWSER_REFRESH -> new RateLimitPolicy(
                    "BROWSER_REFRESH",
                    10,
                    Duration.ofMinutes(15),
                    Duration.ofMinutes(15)
            );
            // Registration: 5 requests per hour.
            case REGISTER -> new RateLimitPolicy(
                    "REGISTER",
                    5,
                    Duration.ofHours(1),
                    Duration.ofHours(1)
            );

            // OTP verification: 10 requests per 15 minutes.
            case VERIFY_OTP -> new RateLimitPolicy(
                    "VERIFY_OTP",
                    10,
                    Duration.ofMinutes(15),
                    Duration.ofMinutes(15)
            );

            // OTP resend: 5 requests per hour.
            case RESEND_OTP -> new RateLimitPolicy(
                    "RESEND_OTP",
                    5,
                    Duration.ofHours(1),
                    Duration.ofHours(1)
            );

            // Forgot password: 5 requests per hour.
            case FORGOT_PASSWORD -> new RateLimitPolicy(
                    "FORGOT_PASSWORD",
                    5,
                    Duration.ofHours(1),
                    Duration.ofHours(1)
            );

            // Reset password: 10 requests per 15 minutes.
            case RESET_PASSWORD -> new RateLimitPolicy(
                    "RESET_PASSWORD",
                    10,
                    Duration.ofMinutes(15),
                    Duration.ofMinutes(15)
            );

            // Shopping assistant: limit public AI usage to control abuse and provider cost.
            case SHOPPING_CHATBOT -> new RateLimitPolicy(
                    "SHOPPING_CHATBOT",
                    20,
                    Duration.ofMinutes(5),
                    Duration.ofMinutes(5)
            );

            default -> null;
        };
    }

    private record RateLimitPolicy(
            String endpoint,
            int maxAttempts,
            Duration window,
            Duration lockDuration
    ) {
    }
}