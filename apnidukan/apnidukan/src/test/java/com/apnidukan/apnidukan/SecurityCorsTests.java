package com.apnidukan.apnidukan;

import com.apnidukan.apnidukan.config.SecurityConfig;
import com.apnidukan.apnidukan.controller.AuthController;
import com.apnidukan.apnidukan.repository.UserRepository;
import com.apnidukan.apnidukan.security.JsonAccessDeniedHandler;
import com.apnidukan.apnidukan.security.JsonAuthenticationEntryPoint;
import com.apnidukan.apnidukan.security.JwtAuthenticationFilter;
import com.apnidukan.apnidukan.security.JwtTokenProvider;
import com.apnidukan.apnidukan.security.MarketplaceUserDetailsService;
import com.apnidukan.apnidukan.service.AuthRateLimiter;
import com.apnidukan.apnidukan.service.AuthService;
import com.apnidukan.apnidukan.service.OtpService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = AuthController.class, properties = "app.cors.allowed-origins=http://localhost:5173")
@Import({SecurityConfig.class, JwtAuthenticationFilter.class})
class SecurityCorsTests {
    private static final String LOCAL_FRONTEND_ORIGIN = "http://localhost:5173";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtTokenProvider tokenProvider;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private MarketplaceUserDetailsService userDetailsService;

    @MockitoBean
    private JsonAuthenticationEntryPoint authenticationEntryPoint;

    @MockitoBean
    private JsonAccessDeniedHandler accessDeniedHandler;

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private OtpService otpService;

    @MockitoBean
    private AuthRateLimiter rateLimiter;

    @Test
    void loginPreflightAllowsLocalFrontendAndRequiredHeadersBeforeAuthentication() throws Exception {
        mockMvc.perform(options("/api/v1/auth/login")
                        .header(HttpHeaders.ORIGIN, LOCAL_FRONTEND_ORIGIN)
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "authorization,content-type"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, LOCAL_FRONTEND_ORIGIN))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS,
                        org.hamcrest.Matchers.containsString("POST")))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS,
                        org.hamcrest.Matchers.allOf(
                                org.hamcrest.Matchers.containsStringIgnoringCase("authorization"),
                                org.hamcrest.Matchers.containsStringIgnoringCase("content-type"))));
    }

    @Test
    void loginPreflightRejectsUnconfiguredOrigins() throws Exception {
        mockMvc.perform(options("/api/v1/auth/login")
                        .header(HttpHeaders.ORIGIN, "http://malicious.example")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "content-type"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
    }

    @Test
    void preflightForProtectedApiIsNotBlockedByAuthentication() throws Exception {
        mockMvc.perform(options("/api/v1/customer/profile")
                        .header(HttpHeaders.ORIGIN, LOCAL_FRONTEND_ORIGIN)
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "authorization"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, LOCAL_FRONTEND_ORIGIN));
    }
}
