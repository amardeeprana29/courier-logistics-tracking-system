package com.courier.logistics.integration;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import com.courier.logistics.security.LoginRateLimiter;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:mysql://localhost:3306/courier_logistics_test_db",
        "spring.datasource.username=courier_test",
        "spring.datasource.password=${COURIER_TEST_DB_PASSWORD}",
        "courier.security.login.rate-limit.per-ip=3",
        "courier.security.login.rate-limit.global=10"
})
@ActiveProfiles("test")
class LoginRateLimitIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {

        assertEquals(
                "courier_logistics_test_db",
                jdbcTemplate.queryForObject("SELECT DATABASE()", String.class));

        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    // 1. Limit login attempts before authentication and validation.

    @Test
    void shouldRateLimitLoginRequestsAndKeepOtherIpsIndependent()
            throws Exception {

        String invalidLogin = """
                {"email":"missing-%s@example.com",
                 "password":"TestOnly!IncorrectPassword"}
                """.formatted(UUID.randomUUID());

        for (int i = 0; i < 2; i++) {

            mockMvc.perform(post("/api/auth/login")
                    .with(request -> {
                        request.setRemoteAddr("192.0.2.10");
                        return request;
                    })
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(invalidLogin))
                    .andExpect(status().isUnauthorized());
        }

        // Validation failures also count.

        mockMvc.perform(post("/api/auth/login")
                .with(request -> {
                    request.setRemoteAddr("192.0.2.10");
                    return request;
                })
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
                .andExpect(status().isBadRequest());

        // A client-supplied forwarding header cannot bypass this cap.

        mockMvc.perform(post("/api/auth/login")
                .with(request -> {
                    request.setRemoteAddr("192.0.2.10");
                    return request;
                })
                .header("X-Forwarded-For", "192.0.2.99")
                .contentType(MediaType.APPLICATION_JSON)
                .content(invalidLogin))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.status").value(429))
                .andExpect(header().string(HttpHeaders.RETRY_AFTER, "60"))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"));

        mockMvc.perform(post("/api/auth/login")
                .with(request -> {
                    request.setRemoteAddr("192.0.2.11");
                    return request;
                })
                .contentType(MediaType.APPLICATION_JSON)
                .content(invalidLogin))
                .andExpect(status().isUnauthorized());

        // The limiter applies to login, not public health.

        mockMvc.perform(get("/actuator/health")
                .with(request -> {
                    request.setRemoteAddr("192.0.2.10");
                    return request;
                }))
                .andExpect(status().isOk());
    }


    // 2. Verify the independent global cap and per-IP cap.

    @Test
    void shouldEnforceGlobalAndPerIpLimits() {

        LoginRateLimiter limiter = new LoginRateLimiter(2, 5);

        assertTrue(limiter.allowRequest("192.0.2.1"));
        assertTrue(limiter.allowRequest("192.0.2.1"));
        assertFalse(limiter.allowRequest("192.0.2.1"));

        assertTrue(limiter.allowRequest("192.0.2.2"));
        assertTrue(limiter.allowRequest("192.0.2.2"));

        assertTrue(limiter.allowRequest("192.0.2.3"));
        assertFalse(limiter.allowRequest("192.0.2.4"));
    }


    // 3. Simultaneous requests must not exceed the per-IP cap.

    @Test
    void shouldEnforceLoginLimitDuringConcurrentRequests()
            throws Exception {

        LoginRateLimiter limiter = new LoginRateLimiter(3, 100);

        List<Callable<Boolean>> tasks = new ArrayList<>();

        for (int i = 0; i < 20; i++) {
            tasks.add(() -> limiter.allowRequest("192.0.2.20"));
        }

        try (var executor = Executors.newFixedThreadPool(8)) {

            var results = executor.invokeAll(tasks);
            int allowed = 0;

            for (var result : results) {
                if (result.get()) {
                    allowed++;
                }
            }

            assertEquals(3, allowed);
        }
    }
}
