package com.electronics.backend.controller;

import com.electronics.backend.entity.Role;
import com.electronics.backend.entity.User;
import com.electronics.backend.enums.AccountStatus;
import com.electronics.backend.repository.RoleRepository;
import com.electronics.backend.repository.UserRepository;

import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class BrowserAuthControllerIntegrationTest {

    private static final String BROWSER_CSRF_URL =
            "/api/auth/browser/csrf";

    private static final String BROWSER_LOGIN_URL =
            "/api/auth/browser/login";

    private static final String BROWSER_REFRESH_URL =
            "/api/auth/browser/refresh";

    private static final String BROWSER_LOGOUT_URL =
            "/api/auth/browser/logout";

    private static final String PASSWORD =
            "TestPassword123!";

    private final String email =
            "browser-" + UUID.randomUUID() + "@example.com";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private User createActiveUser() {

        Role customerRole = roleRepository.findByName("CUSTOMER")
                .orElseThrow();

        User user = new User();

        user.setName("Browser Auth Test User");
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(PASSWORD));
        user.setAccountStatus(AccountStatus.ACTIVE);
        user.setEmailVerifiedAt(LocalDateTime.now());
        user.setFailedLoginAttempts(0);
        user.setRoles(new HashSet<>(List.of(customerRole)));

        return userRepository.saveAndFlush(user);
    }

    private Cookie extractCookie(
            MvcResult result,
            String cookieName
    ) {

        String[] setCookieHeaders =
                result.getResponse().getHeaders("Set-Cookie")
                        .toArray(new String[0]);

        for (String header : setCookieHeaders) {

            if (header.startsWith(cookieName + "=")) {

                String cookiePair = header.split(";", 2)[0];

                int separatorIndex = cookiePair.indexOf('=');

                String cookieValue =
                        cookiePair.substring(separatorIndex + 1);

                return new Cookie(cookieName, cookieValue);
            }
        }

        return null;
    }

    private Cookie obtainCsrfCookie() throws Exception {

        MvcResult result = mockMvc.perform(
                        get(BROWSER_CSRF_URL)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").exists())
                .andExpect(jsonPath("$.headerName")
                        .value("X-XSRF-TOKEN"))
                .andExpect(header().string(
                        "Cache-Control",
                        "no-store"
                ))
                .andReturn();

        Cookie csrfCookie = extractCookie(
                result,
                "XSRF-TOKEN"
        );

        assertNotNull(
                csrfCookie,
                "CSRF cookie must be generated"
        );

        String setCookieHeader =
                result.getResponse().getHeaders("Set-Cookie")
                        .stream()
                        .filter(header ->
                                header.startsWith("XSRF-TOKEN="))
                        .findFirst()
                        .orElseThrow();

        assertFalse(
                setCookieHeader.contains("HttpOnly"),
                "CSRF cookie must be readable by frontend JavaScript"
        );

        return csrfCookie;
    }

    private MvcResult browserLogin(Cookie csrfCookie)
            throws Exception {

        return mockMvc.perform(
                        post(BROWSER_LOGIN_URL)
                                .cookie(csrfCookie)
                                .header(
                                        "X-XSRF-TOKEN",
                                        csrfCookie.getValue()
                                )
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "email": "%s",
                                            "password": "%s"
                                        }
                                        """.formatted(email, PASSWORD))
                )
                .andReturn();
    }

    private void assertRefreshCookieSecurity(String setCookie) {

        assertNotNull(setCookie);

        assertTrue(
                setCookie.startsWith("REFRESH_TOKEN="),
                "Refresh cookie must be present"
        );

        assertTrue(
                setCookie.contains("HttpOnly"),
                "Refresh cookie must be HttpOnly"
        );

        assertTrue(
                setCookie.contains("SameSite=Lax"),
                "Refresh cookie must use SameSite=Lax"
        );

        assertTrue(
                setCookie.contains("Path=/api/auth/browser"),
                "Refresh cookie must use restricted path"
        );
    }

    @Test
    void shouldRejectBrowserLoginWithoutCsrfToken()
            throws Exception {

        createActiveUser();

        mockMvc.perform(
                        post(BROWSER_LOGIN_URL)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "email": "%s",
                                            "password": "%s"
                                        }
                                        """.formatted(email, PASSWORD))
                )
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldLoginWithValidCsrfAndSetHttpOnlyRefreshCookie()
            throws Exception {

        createActiveUser();

        Cookie csrfCookie = obtainCsrfCookie();

        MvcResult result = browserLogin(csrfCookie);

        assertEquals(
                200,
                result.getResponse().getStatus()
        );

        assertEquals(
                "no-store",
                result.getResponse().getHeader("Cache-Control")
        );

        String responseBody =
                result.getResponse().getContentAsString();

        assertTrue(responseBody.contains("accessToken"));
        assertTrue(responseBody.contains("tokenType"));
        assertTrue(responseBody.contains("expiresIn"));

        assertFalse(
                responseBody.contains("refreshToken"),
                "Refresh token must never appear in JSON response"
        );

        String setCookie =
                result.getResponse().getHeaders("Set-Cookie")
                        .stream()
                        .filter(header ->
                                header.startsWith("REFRESH_TOKEN="))
                        .findFirst()
                        .orElse(null);

        assertRefreshCookieSecurity(setCookie);

        assertTrue(
                setCookie.contains("Max-Age=2592000"),
                "Refresh cookie must have a 30-day maximum age"
        );
    }

    @Test
    void shouldRefreshBrowserSessionUsingRefreshCookie()
            throws Exception {

        createActiveUser();

        Cookie csrfCookie = obtainCsrfCookie();

        MvcResult loginResult = browserLogin(csrfCookie);

        assertEquals(
                200,
                loginResult.getResponse().getStatus()
        );

        Cookie refreshCookie = extractCookie(
                loginResult,
                "REFRESH_TOKEN"
        );

        assertNotNull(refreshCookie);

        MvcResult refreshResult = mockMvc.perform(
                        post(BROWSER_REFRESH_URL)
                                .cookie(csrfCookie, refreshCookie)
                                .header(
                                        "X-XSRF-TOKEN",
                                        csrfCookie.getValue()
                                )
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").exists())
                .andExpect(jsonPath("$.tokenType").exists())
                .andExpect(jsonPath("$.expiresIn").exists())
                .andExpect(jsonPath("$.refreshToken").doesNotExist())
                .andExpect(header().string(
                        "Cache-Control",
                        "no-store"
                ))
                .andReturn();

        Cookie rotatedCookie = extractCookie(
                refreshResult,
                "REFRESH_TOKEN"
        );

        assertNotNull(
                rotatedCookie,
                "Rotated refresh cookie must be returned"
        );

        assertNotEquals(
                refreshCookie.getValue(),
                rotatedCookie.getValue(),
                "Refresh token must rotate after successful refresh"
        );

        String setCookie =
                refreshResult.getResponse().getHeaders("Set-Cookie")
                        .stream()
                        .filter(header ->
                                header.startsWith("REFRESH_TOKEN="))
                        .findFirst()
                        .orElse(null);

        assertRefreshCookieSecurity(setCookie);
    }

    @Test
    void shouldRejectBrowserRefreshWithoutRefreshCookie()
            throws Exception {

        Cookie csrfCookie = obtainCsrfCookie();

        mockMvc.perform(
                        post(BROWSER_REFRESH_URL)
                                .cookie(csrfCookie)
                                .header(
                                        "X-XSRF-TOKEN",
                                        csrfCookie.getValue()
                                )
                )
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldLogoutBrowserSessionAndClearRefreshCookie()
            throws Exception {

        createActiveUser();

        Cookie csrfCookie = obtainCsrfCookie();

        MvcResult loginResult = browserLogin(csrfCookie);

        assertEquals(
                200,
                loginResult.getResponse().getStatus()
        );

        Cookie refreshCookie = extractCookie(
                loginResult,
                "REFRESH_TOKEN"
        );

        assertNotNull(refreshCookie);

        MvcResult logoutResult = mockMvc.perform(
                        post(BROWSER_LOGOUT_URL)
                                .cookie(csrfCookie, refreshCookie)
                                .header(
                                        "X-XSRF-TOKEN",
                                        csrfCookie.getValue()
                                )
                )
                .andExpect(status().isNoContent())
                .andExpect(header().string(
                        "Cache-Control",
                        "no-store"
                ))
                .andReturn();

        String clearCookie =
                logoutResult.getResponse().getHeaders("Set-Cookie")
                        .stream()
                        .filter(header ->
                                header.startsWith("REFRESH_TOKEN="))
                        .findFirst()
                        .orElse(null);

        assertNotNull(clearCookie);

        assertTrue(clearCookie.contains("Max-Age=0"));
        assertTrue(clearCookie.contains("HttpOnly"));
        assertTrue(clearCookie.contains("SameSite=Lax"));
        assertTrue(
                clearCookie.contains("Path=/api/auth/browser")
        );
    }

    @Test
    void shouldKeepFlutterJsonLoginWorkingWithoutCsrf()
            throws Exception {

        createActiveUser();

        mockMvc.perform(
                        post("/api/auth/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "email": "%s",
                                            "password": "%s"
                                        }
                                        """.formatted(email, PASSWORD))
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").exists())
                .andExpect(jsonPath("$.refreshToken").exists())
                .andExpect(jsonPath("$.tokenType").exists())
                .andExpect(jsonPath("$.expiresIn").exists());
    }

    @Test
    void shouldRejectBrowserLoginWithInvalidCsrfToken()
            throws Exception {

        createActiveUser();

        Cookie csrfCookie = obtainCsrfCookie();

        mockMvc.perform(
                        post(BROWSER_LOGIN_URL)
                                .cookie(csrfCookie)
                                .header(
                                        "X-XSRF-TOKEN",
                                        "invalid-csrf-token"
                                )
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "email": "%s",
                                            "password": "%s"
                                        }
                                        """.formatted(email, PASSWORD))
                )
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldRejectBrowserRefreshWithInvalidRefreshCookie()
            throws Exception {

        Cookie csrfCookie = obtainCsrfCookie();

        Cookie invalidRefreshCookie = new Cookie(
                "REFRESH_TOKEN",
                "invalid-refresh-token"
        );

        mockMvc.perform(
                        post(BROWSER_REFRESH_URL)
                                .cookie(csrfCookie, invalidRefreshCookie)
                                .header(
                                        "X-XSRF-TOKEN",
                                        csrfCookie.getValue()
                                )
                )
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldRejectRefreshAfterBrowserLogout()
            throws Exception {

        createActiveUser();

        Cookie csrfCookie = obtainCsrfCookie();

        MvcResult loginResult = browserLogin(csrfCookie);

        assertEquals(
                200,
                loginResult.getResponse().getStatus()
        );

        Cookie refreshCookie = extractCookie(
                loginResult,
                "REFRESH_TOKEN"
        );

        assertNotNull(refreshCookie);

        mockMvc.perform(
                        post(BROWSER_LOGOUT_URL)
                                .cookie(csrfCookie, refreshCookie)
                                .header(
                                        "X-XSRF-TOKEN",
                                        csrfCookie.getValue()
                                )
                )
                .andExpect(status().isNoContent());

        mockMvc.perform(
                        post(BROWSER_REFRESH_URL)
                                .cookie(csrfCookie, refreshCookie)
                                .header(
                                        "X-XSRF-TOKEN",
                                        csrfCookie.getValue()
                                )
                )
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldAllowCorsPreflightFromConfiguredFrontend()
            throws Exception {

        mockMvc.perform(
                        org.springframework.test.web.servlet.request
                                .MockMvcRequestBuilders
                                .options(BROWSER_LOGIN_URL)
                                .header(
                                        "Origin",
                                        "http://localhost:5173"
                                )
                                .header(
                                        "Access-Control-Request-Method",
                                        "POST"
                                )
                                .header(
                                        "Access-Control-Request-Headers",
                                        "content-type,x-xsrf-token"
                                )
                )
                .andExpect(status().isOk())
                .andExpect(header().string(
                        "Access-Control-Allow-Origin",
                        "http://localhost:5173"
                ))
                .andExpect(header().string(
                        "Access-Control-Allow-Credentials",
                        "true"
                ));
    }

    @Test
    void shouldLogoutAndClearCookieWhenRefreshTokenIsInvalid()
            throws Exception {

        Cookie csrfCookie = obtainCsrfCookie();

        Cookie invalidRefreshCookie = new Cookie(
                "REFRESH_TOKEN",
                "invalid-refresh-token"
        );

        MvcResult result = mockMvc.perform(
                        post(BROWSER_LOGOUT_URL)
                                .cookie(csrfCookie, invalidRefreshCookie)
                                .header(
                                        "X-XSRF-TOKEN",
                                        csrfCookie.getValue()
                                )
                )
                .andExpect(status().isNoContent())
                .andExpect(header().string(
                        "Cache-Control",
                        "no-store"
                ))
                .andReturn();

        String clearCookie =
                result.getResponse().getHeaders("Set-Cookie")
                        .stream()
                        .filter(header ->
                                header.startsWith("REFRESH_TOKEN="))
                        .findFirst()
                        .orElse(null);

        assertNotNull(
                clearCookie,
                "Logout must clear cookie even with invalid refresh token"
        );

        assertTrue(clearCookie.contains("Max-Age=0"));
        assertTrue(clearCookie.contains("HttpOnly"));
        assertTrue(
                clearCookie.contains("Path=/api/auth/browser")
        );
    }

    // ---------------------------------------------------------
    // Security Headers Tests
    // ---------------------------------------------------------

    @Test
    void shouldReturnExpectedSecurityHeadersOnHttpResponse()
            throws Exception {

        MvcResult result = mockMvc.perform(
                        get(BROWSER_CSRF_URL)
                )
                .andExpect(status().isOk())
                .andExpect(header().string(
                        "X-Content-Type-Options",
                        "nosniff"
                ))
                .andExpect(header().string(
                        "X-Frame-Options",
                        "DENY"
                ))
                .andExpect(header().string(
                        "Referrer-Policy",
                        "strict-origin-when-cross-origin"
                ))
                .andExpect(header().string(
                        "Content-Security-Policy",
                        "default-src 'none'; frame-ancestors 'none'; "
                                + "base-uri 'none'; form-action 'none'"
                ))
                .andReturn();

        assertNull(
                result.getResponse().getHeader("Strict-Transport-Security"),
                "HSTS must not be sent over ordinary HTTP"
        );
    }

    @Test
    void shouldReturnHstsHeaderOnHttpsResponse()
            throws Exception {

        mockMvc.perform(
                        get(BROWSER_CSRF_URL)
                                .secure(true)
                )
                .andExpect(status().isOk())
                .andExpect(header().string(
                        "Strict-Transport-Security",
                        org.hamcrest.Matchers.allOf(
                                org.hamcrest.Matchers.containsString(
                                        "max-age=31536000"
                                ),
                                org.hamcrest.Matchers.containsString(
                                        "includeSubDomains"
                                )
                        )
                ));
    }
}