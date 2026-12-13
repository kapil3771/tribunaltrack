package com.tribunaltrack.identity.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.tribunaltrack.identity.app.UserAdminService;
import com.tribunaltrack.identity.domain.model.User;
import com.tribunaltrack.shared.exception.ValidationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * SEC-005 end-to-end: durable failed-login lockout, admin unlock, password
 * policy and login rate limiting, over real HTTP against a dedicated PostgreSQL
 * instance (its own container so the strict policy does not affect the shared
 * test context). String JSON bodies are used so no ObjectMapper wiring is needed.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class LoginSecurityIT {

    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine")
                    .withDatabaseName("tribunaltrack")
                    .withUsername("tribunaltrack")
                    .withPassword("tribunaltrack");

    static {
        POSTGRES.start();
    }

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("security.jwt.private-key-location", () -> "classpath:keys/test-private.pem");
        registry.add("security.jwt.public-key-location", () -> "classpath:keys/test-public.pem");
        registry.add("security.pii.encryption-key",
                () -> "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=");
        registry.add("security.identity.password-policy.min-length", () -> "10");
        registry.add("security.identity.password-policy.require-digit", () -> "true");
        registry.add("security.identity.password-policy.require-special", () -> "true");
        registry.add("security.identity.lockout.max-failed-attempts", () -> "3");
        registry.add("security.identity.lockout.lock-duration", () -> "PT15M");
        registry.add("security.identity.rate-limit.enabled", () -> "true");
        registry.add("security.identity.rate-limit.max-attempts", () -> "10");
        registry.add("security.identity.rate-limit.window", () -> "PT1M");
    }

    private static final String USER = "lock.it";
    private static final String PASSWORD = "Str0ng-Passphrase!";
    private static final String WEAK = "weak";

    @Autowired private MockMvc mockMvc;
    @Autowired private UserAdminService userAdminService;

    @BeforeEach
    void seed() {
        boolean exists = userAdminService.listUsers().stream()
                .anyMatch(u -> u.username().value().equals(USER));
        if (!exists) {
            userAdminService.provision(USER, PASSWORD, USER, USER + "@example.test", "IO");
        }
    }

    @Test
    void locksAfterConfiguredFailuresAndAdminUnlockRestoresAccess() throws Exception {
        // Use a unique caller key so this test does not consume another test's budget.
        String caller = "203.0.113.10";
        for (int i = 0; i < 3; i++) {
            mockMvc.perform(post("/api/v1/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .header("X-Forwarded-For", caller)
                            .content("{\"username\":\"" + USER + "\",\"password\":\"Wrong-0000!\"}"))
                    .andExpect(status().isUnauthorized());
        }
        // Correct password is refused while the temporary lockout is in force.
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Forwarded-For", caller)
                        .content("{\"username\":\"" + USER + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isUnauthorized());

        // Admin unlock clears the lockout; login then succeeds.
        User locked = userAdminService.listUsers().stream()
                .filter(u -> u.username().value().equals(USER)).findFirst().orElseThrow();
        userAdminService.setLocked(locked.id(), false);
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Forwarded-For", caller)
                        .content("{\"username\":\"" + USER + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void passwordPolicyRejectsWeakPasswords() {
        org.assertj.core.api.Assertions.assertThatThrownBy(
                        () -> userAdminService.provision("weak.it", WEAK, "weak", null, "IO"))
                .isInstanceOf(ValidationException.class);
    }

    @Test
    void rateLimiterRejectsBurstsWith429() throws Exception {
        String caller = "198.51.100.77";
        // max-attempts=10: the 11th attempt from the same caller is throttled.
        for (int i = 0; i < 10; i++) {
            mockMvc.perform(post("/api/v1/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .header("X-Forwarded-For", caller)
                            .content("{\"username\":\"nobody.it\",\"password\":\"Wrong-0000!\"}"))
                    .andExpect(status().isUnauthorized());
        }
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Forwarded-For", caller)
                        .content("{\"username\":\"nobody.it\",\"password\":\"Wrong-0000!\"}"))
                .andExpect(status().isTooManyRequests());
    }
}
