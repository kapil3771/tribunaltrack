package com.tribunaltrack.identity.infra.bootstrap;

import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.tribunaltrack.support.PostgresIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.ObjectMapper;

/**
 * Proves the development-only initial-user bootstrap (Patch A) provisions an
 * ADMIN that can authenticate and use a permission-guarded endpoint, end to end
 * against real PostgreSQL. The bootstrap is activated exactly as documented:
 * the {@code dev} profile plus environment-style properties. In the default
 * profile the bootstrap bean does not exist (see
 * {@link InitialUserProvisionerTest} for the fail-safe cases).
 */
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class InitialUserBootstrapIT extends PostgresIntegrationTest {

    private static final String BOOTSTRAP_USERNAME = "boot.admin";
    private static final String BOOTSTRAP_PASSWORD = "bootstrap-password-123";

    @DynamicPropertySource
    static void bootstrapProperties(DynamicPropertyRegistry registry) {
        registry.add("app.bootstrap.initial-user.enabled", () -> "true");
        registry.add("app.bootstrap.initial-user.username", () -> BOOTSTRAP_USERNAME);
        registry.add("app.bootstrap.initial-user.password", () -> BOOTSTRAP_PASSWORD);
        registry.add("app.bootstrap.initial-user.role", () -> "ADMIN");
    }

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;

    @Test
    void bootstrappedAdminAuthenticatesAndUsesGuardedEndpoint() throws Exception {
        MvcResult login = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + BOOTSTRAP_USERNAME + "\","
                                + "\"password\":\"" + BOOTSTRAP_PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken", notNullValue()))
                .andReturn();

        String token = objectMapper
                .readTree(login.getResponse().getContentAsString())
                .get("accessToken")
                .asText();

        mockMvc.perform(get("/api/v1/users").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }
}
