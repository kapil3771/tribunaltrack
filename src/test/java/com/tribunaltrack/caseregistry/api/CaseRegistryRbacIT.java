package com.tribunaltrack.caseregistry.api;

import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.tribunaltrack.identity.app.UserAdminService;
import com.tribunaltrack.support.PostgresIntegrationTest;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.ObjectMapper;

/**
 * End-to-end RBAC proof for the Case Registry (Patch A) against real PostgreSQL
 * and real HTTP. Exercises the V11 grants through the full security stack: the
 * seeded IO authenticates, is allowed by {@code @PreAuthorize} to register and
 * read a case, while a role without {@code CASE_CREATE} is authenticated but
 * forbidden.
 */
@AutoConfigureMockMvc
class CaseRegistryRbacIT extends PostgresIntegrationTest {

    private static final String IO_USERNAME = "io.rbac";
    private static final String IO_PASSWORD = "io-rbac-password-123";
    private static final String SLSA_USERNAME = "slsa.rbac";
    private static final String SLSA_PASSWORD = "slsa-rbac-password-123";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserAdminService userAdminService;

    @BeforeEach
    void seedUsers() {
        provisionIfAbsent(IO_USERNAME, IO_PASSWORD, "IO");
        provisionIfAbsent(SLSA_USERNAME, SLSA_PASSWORD, "SLSA_REP");
    }

    @Test
    void provisionedIoAuthenticatesAndCreatesThenReadsCase() throws Exception {
        String token = accessToken(IO_USERNAME, IO_PASSWORD);

        MvcResult created = mockMvc.perform(post("/api/v1/cases")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(caseBody(uniqueFir())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", notNullValue()))
                .andExpect(jsonPath("$.firNumber", notNullValue()))
                .andReturn();

        long caseId = objectMapper
                .readTree(created.getResponse().getContentAsString())
                .get("id")
                .asLong();

        mockMvc.perform(get("/api/v1/cases/" + caseId).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(caseId));
    }

    @Test
    void authenticatedRoleWithoutCaseCreateIsForbidden() throws Exception {
        String token = accessToken(SLSA_USERNAME, SLSA_PASSWORD);

        mockMvc.perform(post("/api/v1/cases")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(caseBody(uniqueFir())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    // --- helpers ------------------------------------------------------------

    private void provisionIfAbsent(String username, String password, String role) {
        boolean exists = userAdminService.listUsers().stream()
                .anyMatch(u -> u.username().value().equals(username));
        if (!exists) {
            userAdminService.provision(
                    username, password, username, username + "@example.test", role);
        }
    }

    private static String uniqueFir() {
        return "RBAC/" + UUID.randomUUID().toString().substring(0, 8);
    }

    private String accessToken(String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper
                .readTree(result.getResponse().getContentAsString())
                .get("accessToken")
                .asText();
    }

    private static String caseBody(String firNumber) {
        return "{"
                + "\"firNumber\":\"" + firNumber + "\","
                + "\"firDate\":\"2026-01-02\","
                + "\"policeStation\":\"RBAC Police Station\","
                + "\"section\":\"279 IPC\","
                + "\"accidentDate\":\"2026-01-05\","
                + "\"accidentPlace\":\"NH-48\","
                + "\"natureOfAccident\":\"INJURY\""
                + "}";
    }
}
