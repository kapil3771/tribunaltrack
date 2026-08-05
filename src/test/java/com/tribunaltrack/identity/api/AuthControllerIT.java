package com.tribunaltrack.identity.api;

import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.tribunaltrack.identity.app.UserAdminService;
import com.tribunaltrack.support.PostgresIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * End-to-end authentication and RBAC flow over real HTTP against a real
 * PostgreSQL instance (Blueprint §7 Auth, §9 RBAC). Exercises the whole stack:
 * the {@link org.springframework.security.web.SecurityFilterChain}, the JWT
 * filter, RS256 issue/verify, refresh rotation, logout revocation, and
 * {@code @PreAuthorize} authority checks — none of which the unit tests cover
 * because they stub the token service and skip Spring Security.
 *
 * <p>Seeds users through {@link UserAdminService} so passwords are hashed with
 * the production BCrypt hasher and bound to the V2-seeded roles (ADMIN holds
 * every identity permission; IO holds none).
 */
@AutoConfigureMockMvc
class AuthControllerIT extends PostgresIntegrationTest {

    private static final String ADMIN_USERNAME = "admin.it";
    private static final String ADMIN_PASSWORD = "admin-password-123";
    private static final String IO_USERNAME = "io.it";
    private static final String IO_PASSWORD = "io-password-123";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserAdminService userAdminService;

    @BeforeEach
    void seedUsers() {
        provisionIfAbsent(ADMIN_USERNAME, ADMIN_PASSWORD, "ADMIN");
        provisionIfAbsent(IO_USERNAME, IO_PASSWORD, "IO");
    }

    private void provisionIfAbsent(String username, String password, String role) {
        boolean exists = userAdminService.listUsers().stream()
                .anyMatch(u -> u.username().value().equals(username));
        if (!exists) {
            userAdminService.provision(username, password, username, username + "@example.test", role);
        }
    }

    @Test
    void loginReturnsTokenPairForValidCredentials() throws Exception {
        mockMvc.perform(login(ADMIN_USERNAME, ADMIN_PASSWORD))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken", notNullValue()))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.refreshToken", notNullValue()))
                .andExpect(jsonPath("$.accessExpiresAt", notNullValue()))
                .andExpect(jsonPath("$.refreshExpiresAt", notNullValue()));
    }

    @Test
    void loginWithBadPasswordIsRejectedWithProblemDetail() throws Exception {
        mockMvc.perform(login(ADMIN_USERNAME, "wrong-password"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("Content-Type", "application/problem+json"))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.title", notNullValue()));
    }

    @Test
    void loginWithMissingFieldsIsBadRequest() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"\",\"password\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void accessTokenAuthorizesAdminOnlyEndpoint() throws Exception {
        String accessToken = accessToken(ADMIN_USERNAME, ADMIN_PASSWORD);

        mockMvc.perform(get("/api/v1/users").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", notNullValue()));
    }

    @Test
    void protectedEndpointWithoutTokenIsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/v1/users"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void protectedEndpointWithInvalidTokenIsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/v1/users").header("Authorization", "Bearer not-a-real-jwt"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void authenticatedUserWithoutPermissionIsForbidden() throws Exception {
        // IO role carries no identity-management permissions → authenticated but not authorized.
        String ioToken = accessToken(IO_USERNAME, IO_PASSWORD);

        mockMvc.perform(get("/api/v1/users").header("Authorization", "Bearer " + ioToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void refreshRotatesTokenAndOldRefreshTokenIsRejected() throws Exception {
        JsonNode first = tokens(ADMIN_USERNAME, ADMIN_PASSWORD);
        String firstRefresh = first.get("refreshToken").asText();

        // Exchange the refresh token — must yield a *different* refresh token (rotation).
        MvcResult rotated = mockMvc.perform(refresh(firstRefresh))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.refreshToken", notNullValue()))
                .andReturn();
        String secondRefresh =
                objectMapper.readTree(rotated.getResponse().getContentAsString())
                        .get("refreshToken").asText();

        org.assertj.core.api.Assertions.assertThat(secondRefresh).isNotEqualTo(firstRefresh);

        // Reusing the now-revoked original refresh token is rejected (reuse detection).
        mockMvc.perform(refresh(firstRefresh))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void logoutRevokesRefreshTokenSoItCannotBeReused() throws Exception {
        JsonNode tokens = tokens(ADMIN_USERNAME, ADMIN_PASSWORD);
        String accessToken = tokens.get("accessToken").asText();
        String refreshToken = tokens.get("refreshToken").asText();

        // Logout requires authentication (it is not a public endpoint); present the
        // access token alongside the refresh token to be revoked.
        mockMvc.perform(post("/api/v1/auth/logout")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(refreshBody(refreshToken)))
                .andExpect(status().isNoContent());

        // After logout the refresh token is revoked → refresh is rejected.
        mockMvc.perform(refresh(refreshToken))
                .andExpect(status().isUnauthorized());
    }

    // --- helpers ------------------------------------------------------------

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder login(
            String username, String password) {
        return post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format(
                        "{\"username\":\"%s\",\"password\":\"%s\"}", username, password));
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder refresh(
            String refreshToken) {
        return post("/api/v1/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content(refreshBody(refreshToken));
    }

    private static String refreshBody(String refreshToken) {
        return String.format("{\"refreshToken\":\"%s\"}", refreshToken);
    }

    private JsonNode tokens(String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(login(username, password))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private String accessToken(String username, String password) throws Exception {
        return tokens(username, password).get("accessToken").asText();
    }
}
