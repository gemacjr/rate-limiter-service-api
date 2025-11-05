package com.swiftbeard.rate_limiter_service_api.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class DemoControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @BeforeEach
    void setUp() {
        // Clean up Redis before each test
        redisTemplate.getConnectionFactory().getConnection().flushDb();
    }

    @Test
    void testDefaultRateLimit() throws Exception {
        // Should allow requests
        mockMvc.perform(get("/api/demo/default"))
                .andExpect(status().isOk())
                .andExpect(header().exists("X-RateLimit-Limit"))
                .andExpect(header().exists("X-RateLimit-Remaining"))
                .andExpect(header().exists("X-RateLimit-Reset"));
    }

    @Test
    void testStrictRateLimit() throws Exception {
        // Make 5 requests (at limit)
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(get("/api/demo/strict"))
                    .andExpect(status().isOk());
        }

        // 6th request should be rate limited
        mockMvc.perform(get("/api/demo/strict"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.error").value("Too Many Requests"))
                .andExpect(header().exists("Retry-After"));
    }

    @Test
    void testPerSecondRateLimit() throws Exception {
        // Make 2 requests (at limit)
        for (int i = 0; i < 2; i++) {
            mockMvc.perform(get("/api/demo/per-second"))
                    .andExpect(status().isOk());
        }

        // 3rd request should be rate limited
        mockMvc.perform(get("/api/demo/per-second"))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void testUnlimitedEndpoint() throws Exception {
        // Should allow many requests without rate limiting
        for (int i = 0; i < 10; i++) {
            mockMvc.perform(get("/api/demo/unlimited"))
                    .andExpect(status().isOk());
        }
    }

    @Test
    void testUserBasedRateLimit() throws Exception {
        // Requests from different users should have separate limits
        mockMvc.perform(get("/api/demo/user-based")
                        .header("X-User-ID", "user1"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/demo/user-based")
                        .header("X-User-ID", "user2"))
                .andExpect(status().isOk());
    }

    @Test
    void testApiKeyBasedRateLimit() throws Exception {
        // Requests with different API keys should have separate limits
        mockMvc.perform(get("/api/demo/api-key-based")
                        .header("X-API-Key", "key1"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/demo/api-key-based")
                        .header("X-API-Key", "key2"))
                .andExpect(status().isOk());
    }

    @Test
    void testCustomHeaderRateLimit() throws Exception {
        // Requests with different client IDs should have separate limits
        mockMvc.perform(get("/api/demo/custom-header")
                        .header("X-Client-ID", "client1"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/demo/custom-header")
                        .header("X-Client-ID", "client2"))
                .andExpect(status().isOk());
    }
}
