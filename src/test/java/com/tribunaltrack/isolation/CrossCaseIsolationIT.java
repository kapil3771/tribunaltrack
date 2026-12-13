package com.tribunaltrack.isolation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.tribunaltrack.identity.app.UserAdminService;
import com.tribunaltrack.support.PostgresIntegrationTest;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.ObjectMapper;

/**
 * TEST-001 cross-case authorization isolation suite for the resource families
 * not covered by the AUTH-002 patch-era tests: documents, forms, investigation,
 * and case-registry subresources.
 *
 * <p>An IO owns Case A and is authorised (by RBAC) to read and write these
 * resources; a second IO owns Case B. Every attempt to reach Case B's records by
 * supplying Case B's case id, award-free resource id, or nested path must be
 * denied, and no foreign record may be created or mutated. Same-case controls
 * prove the endpoints work for the authorised owner.
 */
@AutoConfigureMockMvc
@TestPropertySource(properties = "app.documents.storage.type=postgresql")
class CrossCaseIsolationIT extends PostgresIntegrationTest {

    private static final String IO = "io.xcase";
    private static final String IO2 = "io.xcase2";
    private static final String PASSWORD = "cross-case-it-password-1";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserAdminService userAdminService;
    @Autowired private JdbcTemplate jdbc;

    @BeforeEach
    void seedUsers() {
        provisionIfAbsent(IO, "IO");
        provisionIfAbsent(IO2, "IO");
    }

    @Test
    void ioCannotReachAnotherOfficersDocuments() throws Exception {
        String ioToken = accessToken(IO);
        String otherIoToken = accessToken(IO2);
        long caseA = createCase(ioToken);
        long caseB = createCase(otherIoToken);
        long documentOnB = uploadDocument(otherIoToken, caseB, "foreign.pdf", "foreign-bytes");

        mockMvc.perform(get("/api/v1/documents/" + documentOnB + "/versions/1/download")
                        .header("Authorization", bearer(otherIoToken)))
                .andExpect(status().isOk())
                .andExpect(content().bytes("%PDF-1.4 foreign-bytes".getBytes()));

        // Reads addressed by case id, document id, and nested version/download paths.
        mockMvc.perform(get("/api/v1/cases/" + caseB + "/documents").header("Authorization", bearer(ioToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/documents/" + documentOnB).header("Authorization", bearer(ioToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/documents/" + documentOnB + "/versions").header("Authorization", bearer(ioToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/documents/" + documentOnB + "/versions/1/download")
                        .header("Authorization", bearer(ioToken)))
                .andExpect(status().isForbidden());

        // Writes: upload to a foreign case, version a foreign document, change visibility, archive.
        mockMvc.perform(multipart("/api/v1/cases/" + caseB + "/documents")
                        .file(new MockMultipartFile("file", "x.pdf", "application/pdf", "%PDF-1.4 x".getBytes()))
                        .param("category", "MEDICAL_RECORD").param("title", "x")
                        .header("Authorization", bearer(ioToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(multipart("/api/v1/documents/" + documentOnB + "/versions")
                        .file(new MockMultipartFile("file", "v2.pdf", "application/pdf", "%PDF-1.4 v2".getBytes()))
                        .header("Authorization", bearer(ioToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/v1/documents/" + documentOnB + "/visibility")
                        .header("Authorization", bearer(ioToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"visibility\":\"ASSIGNED_CASE_PARTICIPANTS\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/v1/documents/" + documentOnB).header("Authorization", bearer(ioToken)))
                .andExpect(status().isForbidden());

        // No foreign record was created or mutated.
        assertThat(count("documents", caseB)).isEqualTo(1);
        assertThat(documentVersionCount(documentOnB)).isEqualTo(1);

        // Same-case control: the owner can list and upload on their own case.
        mockMvc.perform(get("/api/v1/cases/" + caseA + "/documents").header("Authorization", bearer(ioToken)))
                .andExpect(status().isOk());
        uploadDocument(ioToken, caseA, "mine.pdf", "mine-bytes");
    }

    @Test
    void ioCannotReachAnotherOfficersForms() throws Exception {
        String ioToken = accessToken(IO);
        long caseA = createCase(ioToken);
        long caseB = createCase(accessToken(IO2));
        long submissionOnB = submitFormI(accessToken(IO2), caseB);

        mockMvc.perform(get("/api/v1/cases/" + caseB + "/forms").header("Authorization", bearer(ioToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/forms/" + submissionOnB).header("Authorization", bearer(ioToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/forms/" + submissionOnB + "/pdf").header("Authorization", bearer(ioToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/cases/" + caseB + "/forms/I")
                        .header("Authorization", bearer(ioToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"payload\":{\"k\":\"v\"}}"))
                .andExpect(status().isForbidden());

        assertThat(count("form_submissions", caseB)).isEqualTo(1);

        // Same-case control: the owner lists and submits on their own case.
        mockMvc.perform(get("/api/v1/cases/" + caseA + "/forms").header("Authorization", bearer(ioToken)))
                .andExpect(status().isOk());
        submitFormI(ioToken, caseA);
    }

    @Test
    void ioCannotReachAnotherOfficersInvestigation() throws Exception {
        String ioToken = accessToken(IO);
        long caseA = createCase(ioToken);
        long caseB = createCase(accessToken(IO2));

        mockMvc.perform(get("/api/v1/cases/" + caseB + "/accident-details").header("Authorization", bearer(ioToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/v1/cases/" + caseB + "/accident-details")
                        .header("Authorization", bearer(ioToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"severity\":\"MINOR\",\"accidentSpot\":\"NH-48\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/cases/" + caseB + "/site-plan").header("Authorization", bearer(ioToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/cases/" + caseB + "/mechanical-inspections").header("Authorization", bearer(ioToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/cases/" + caseB + "/mechanical-inspections")
                        .header("Authorization", bearer(ioToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/cases/" + caseB + "/treatments").header("Authorization", bearer(ioToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/cases/" + caseB + "/verifications").header("Authorization", bearer(ioToken)))
                .andExpect(status().isForbidden());

        assertThat(count("accident_details", caseB)).isZero();
        assertThat(count("mechanical_inspections", caseB)).isZero();

        // Same-case control: the owner can save and read its own accident details.
        mockMvc.perform(put("/api/v1/cases/" + caseA + "/accident-details")
                        .header("Authorization", bearer(ioToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"severity\":\"MINOR\",\"accidentSpot\":\"NH-48\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/cases/" + caseA + "/accident-details").header("Authorization", bearer(ioToken)))
                .andExpect(status().isOk());
    }

    @Test
    void ioCannotReachAnotherOfficersCaseOrSubresources() throws Exception {
        String ioToken = accessToken(IO);
        long caseA = createCase(ioToken);
        long caseB = createCase(accessToken(IO2));
        String sectionB = caseSection(caseB);

        // Case read, dashboard, and amendment.
        mockMvc.perform(get("/api/v1/cases/" + caseB).header("Authorization", bearer(ioToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/cases/" + caseB + "/dashboard").header("Authorization", bearer(ioToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/v1/cases/" + caseB)
                        .header("Authorization", bearer(ioToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accidentDate\":\"2026-02-05\",\"section\":\"304A IPC\"}"))
                .andExpect(status().isForbidden());

        // Subresources: stakeholders, vehicles, insurance.
        mockMvc.perform(get("/api/v1/cases/" + caseB + "/stakeholders").header("Authorization", bearer(ioToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/cases/" + caseB + "/stakeholders")
                        .header("Authorization", bearer(ioToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"CLAIMANT\",\"name\":\"Intruder\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/cases/" + caseB + "/vehicles").header("Authorization", bearer(ioToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/cases/" + caseB + "/vehicles")
                        .header("Authorization", bearer(ioToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"registrationNumber\":\"MH00XX0000\",\"offending\":true}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/cases/" + caseB + "/insurance").header("Authorization", bearer(ioToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/cases/" + caseB + "/insurance")
                        .header("Authorization", bearer(ioToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"policyNumber\":\"X\",\"insurerName\":\"Y\"}"))
                .andExpect(status().isForbidden());

        // Nothing foreign was created; the foreign case was not amended.
        assertThat(count("persons", caseB)).isZero();
        assertThat(count("vehicles", caseB)).isZero();
        assertThat(count("insurance_policies", caseB)).isZero();
        assertThat(caseSection(caseB)).isEqualTo(sectionB);

        // The list endpoint never leaks the foreign case.
        MvcResult list = mockMvc.perform(get("/api/v1/cases").header("Authorization", bearer(ioToken)))
                .andExpect(status().isOk())
                .andReturn();
        List<Long> visibleIds = new ArrayList<>();
        objectMapper.readTree(list.getResponse().getContentAsString())
                .forEach(node -> visibleIds.add(node.get("id").asLong()));
        assertThat(visibleIds).contains(caseA).doesNotContain(caseB);

        // Same-case control: the owner reads its own case and adds a stakeholder.
        mockMvc.perform(get("/api/v1/cases/" + caseA).header("Authorization", bearer(ioToken)))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/cases/" + caseA + "/stakeholders")
                        .header("Authorization", bearer(ioToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"CLAIMANT\",\"name\":\"Owner Claimant\"}"))
                .andExpect(status().isCreated());
    }

    // --- helpers ------------------------------------------------------------

    private String bearer(String token) {
        return "Bearer " + token;
    }

    private long uploadDocument(String token, long caseId, String filename, String content) throws Exception {
        MvcResult result = mockMvc.perform(multipart("/api/v1/cases/" + caseId + "/documents")
                        .file(new MockMultipartFile("file", filename, "application/pdf", ("%PDF-1.4 " + content).getBytes()))
                        .param("category", "MEDICAL_RECORD")
                        .param("title", filename)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .get("documentId").asLong();
    }

    private long submitFormI(String token, long caseId) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/cases/" + caseId + "/forms/I")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"payload\":{\"k\":\"v\"}}"))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private int count(String table, long caseId) {
        return jdbc.queryForObject(
                "SELECT count(*) FROM " + table + " WHERE case_id = ?", Integer.class, caseId);
    }

    private int documentVersionCount(long documentId) {
        return jdbc.queryForObject(
                "SELECT count(*) FROM document_versions WHERE document_id = ?", Integer.class, documentId);
    }

    private String caseSection(long caseId) {
        return jdbc.queryForObject("SELECT section FROM cases WHERE id = ?", String.class, caseId);
    }

    private void provisionIfAbsent(String username, String role) {
        boolean exists = userAdminService.listUsers().stream()
                .anyMatch(u -> u.username().value().equals(username));
        if (!exists) {
            userAdminService.provision(username, PASSWORD, username, username + "@example.test", role);
        }
    }

    private long createCase(String token) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/cases")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firNumber\":\"XCASE/" + UUID.randomUUID().toString().substring(0, 8) + "\","
                                + "\"firDate\":\"2026-02-02\",\"policeStation\":\"XCASE Police Station\","
                                + "\"section\":\"279 IPC\",\"accidentDate\":\"2026-02-05\","
                                + "\"accidentPlace\":\"NH-48\",\"natureOfAccident\":\"INJURY\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private String accessToken(String username) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("accessToken").asText();
    }
}
