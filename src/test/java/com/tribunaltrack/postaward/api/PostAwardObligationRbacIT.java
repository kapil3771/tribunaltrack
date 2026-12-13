package com.tribunaltrack.postaward.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.tribunaltrack.identity.app.UserAdminService;
import com.tribunaltrack.identity.domain.repository.UserRepository;
import com.tribunaltrack.identity.domain.vo.Username;
import com.tribunaltrack.support.PostgresIntegrationTest;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.ObjectMapper;

/**
 * End-to-end proof of persisted post-award obligation tracking (Decision B):
 * RBAC (manage is Tribunal-staff only, IO gets read on its own cases), case
 * scoping, award/case scoping, evidence-gated completion, and audit capture
 * against real PostgreSQL/Flyway and the full HTTP security stack.
 */
@AutoConfigureMockMvc
class PostAwardObligationRbacIT extends PostgresIntegrationTest {

    private static final String IO = "io.post";
    private static final String IO2 = "io.post2";
    private static final String CLERK = "clerk.post";
    private static final String PASSWORD = "post-award-it-password-1";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserAdminService userAdminService;
    @Autowired private UserRepository userRepository;
    @Autowired private JdbcTemplate jdbc;

    @BeforeEach
    void seedUsers() {
        provisionIfAbsent(IO, "IO");
        provisionIfAbsent(IO2, "IO");
        provisionIfAbsent(CLERK, "TRIBUNAL_CLERK");
    }

    @Test
    void clerkCreatesReadsAndAuditsAnObligation() throws Exception {
        long caseId = createCase(accessToken(IO));
        String clerkToken = accessToken(CLERK);

        long obligationId = createObligation(clerkToken, caseId, "null",
                "\"category\":\"MODE_OF_RELEASE\",\"recipient\":\"Claimant\"", 201);

        mockMvc.perform(get("/api/v1/post-award-obligations/" + obligationId)
                        .header("Authorization", "Bearer " + clerkToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.responsibleParty").value("TRIBUNAL"))
                .andExpect(jsonPath("$.tribunalControlled").value(true))
                .andExpect(jsonPath("$.completedAt").doesNotExist());

        mockMvc.perform(get("/api/v1/cases/" + caseId + "/post-award-obligations")
                        .header("Authorization", "Bearer " + clerkToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(obligationId));

        Integer audited = jdbc.queryForObject(
                "SELECT count(*) FROM audit_logs WHERE action = 'POST_AWARD_OBLIGATION_RECORDED'"
                        + " AND record_id = ?",
                Integer.class, String.valueOf(obligationId));
        assertThat(audited).isGreaterThanOrEqualTo(1);
    }

    @Test
    void ioCannotManageButCanReadItsOwnCase() throws Exception {
        long caseId = createCase(accessToken(IO));
        String ioToken = accessToken(IO);

        mockMvc.perform(post("/api/v1/cases/" + caseId + "/post-award-obligations")
                        .header("Authorization", "Bearer " + ioToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"category\":\"MODE_OF_RELEASE\",\"recipient\":\"Claimant\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/cases/" + caseId + "/post-award-obligations")
                        .header("Authorization", "Bearer " + ioToken))
                .andExpect(status().isOk());
    }

    @Test
    void ioCannotReadAnotherOfficersCase() throws Exception {
        long otherCase = createCase(accessToken(IO2));
        mockMvc.perform(get("/api/v1/cases/" + otherCase + "/post-award-obligations")
                        .header("Authorization", "Bearer " + accessToken(IO)))
                .andExpect(status().isForbidden());
    }

    @Test
    void externalDutyCannotBeCompletedWithoutEvidence() throws Exception {
        long caseId = createCase(accessToken(IO));
        String clerkToken = accessToken(CLERK);
        long obligationId = createObligation(clerkToken, caseId, "null",
                "\"category\":\"IO_COPY_TO_CRIMINAL_COURT\",\"recipient\":\"Criminal Court\"", 201);

        // No evidence: bean validation rejects, record stays OPEN.
        mockMvc.perform(patch("/api/v1/post-award-obligations/" + obligationId + "/complete")
                        .header("Authorization", "Bearer " + clerkToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"completedAt\":\"2026-03-05\",\"outcome\":\"Filed\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/post-award-obligations/" + obligationId)
                        .header("Authorization", "Bearer " + clerkToken))
                .andExpect(jsonPath("$.status").value("OPEN"));

        // With evidence: completed and audited.
        mockMvc.perform(patch("/api/v1/post-award-obligations/" + obligationId + "/complete")
                        .header("Authorization", "Bearer " + clerkToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"completedAt\":\"2026-03-05\",\"evidenceReference\":\"CC/2026/17\","
                                + "\"outcome\":\"Award copy filed\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.completedAt").value("2026-03-05"))
                .andExpect(jsonPath("$.responsibleParty").value("INVESTIGATING_OFFICER"));

        Integer transitions = jdbc.queryForObject(
                "SELECT count(*) FROM audit_logs"
                        + " WHERE action = 'POST_AWARD_OBLIGATION_STATUS_CHANGED' AND record_id = ?",
                Integer.class, String.valueOf(obligationId));
        assertThat(transitions).isGreaterThanOrEqualTo(1);
    }

    @Test
    void dueDateRequiresAnExplicitSource() throws Exception {
        long caseId = createCase(accessToken(IO));
        String clerkToken = accessToken(CLERK);

        mockMvc.perform(post("/api/v1/cases/" + caseId + "/post-award-obligations")
                        .header("Authorization", "Bearer " + clerkToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"category\":\"MODE_OF_RELEASE\",\"recipient\":\"Claimant\","
                                + "\"dueDate\":\"2026-03-01\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void obligationCannotReferenceAnAwardFromAnotherCase() throws Exception {
        String ioToken = accessToken(IO);
        long caseA = createCase(ioToken);
        long caseB = createCase(ioToken);
        long awardOnB = insertAward(caseB);

        mockMvc.perform(post("/api/v1/cases/" + caseA + "/post-award-obligations")
                        .header("Authorization", "Bearer " + accessToken(CLERK))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"category\":\"MODE_OF_RELEASE\",\"recipient\":\"Claimant\","
                                + "\"awardId\":" + awardOnB + "}"))
                .andExpect(status().isNotFound());

        // Database-level defence in depth: the composite FK refuses the mismatch.
        assertThatThrownBy(() -> jdbc.update(
                        "INSERT INTO post_award_obligations"
                                + " (case_id, award_id, category, responsible_party, recipient, status)"
                                + " VALUES (?, ?, 'MODE_OF_RELEASE', 'TRIBUNAL', 'Claimant', 'OPEN')",
                        caseA, awardOnB))
                .isInstanceOf(DataIntegrityViolationException.class);

        // A well-formed obligation on the award's own case persists.
        jdbc.update("INSERT INTO post_award_obligations"
                        + " (case_id, award_id, category, responsible_party, recipient, status)"
                        + " VALUES (?, ?, 'MODE_OF_RELEASE', 'TRIBUNAL', 'Claimant', 'OPEN')",
                caseB, awardOnB);
    }

    @Test
    void unknownObligationIsNotFound() throws Exception {
        mockMvc.perform(get("/api/v1/post-award-obligations/99999999")
                        .header("Authorization", "Bearer " + accessToken(CLERK)))
                .andExpect(status().isNotFound());
    }

    @Test
    void ioCannotReachForeignObligationViaIdOrAwardListAndDataIsUntouched() throws Exception {
        String clerkToken = accessToken(CLERK);
        long caseB = createCase(accessToken(IO2));
        long awardB = insertAward(caseB);
        long obligationOnB = createObligation(clerkToken, caseB, String.valueOf(awardB),
                "\"category\":\"MODE_OF_RELEASE\",\"recipient\":\"Claimant\"", 201);

        String ioToken = accessToken(IO);

        // Insecure direct object reference: obligation id from another case.
        mockMvc.perform(get("/api/v1/post-award-obligations/" + obligationOnB)
                        .header("Authorization", "Bearer " + ioToken))
                .andExpect(status().isForbidden());

        // Nested alternate path: award-scoped list for a foreign award.
        mockMvc.perform(get("/api/v1/awards/" + awardB + "/post-award-obligations")
                        .header("Authorization", "Bearer " + ioToken))
                .andExpect(status().isForbidden());

        // A rejected management attempt must not mutate the record.
        mockMvc.perform(patch("/api/v1/post-award-obligations/" + obligationOnB + "/cancel")
                        .header("Authorization", "Bearer " + ioToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"unauthorized\"}"))
                .andExpect(status().isForbidden());

        assertThat(obligationStatus(obligationOnB)).isEqualTo("OPEN");
    }

    // --- helpers ------------------------------------------------------------
    private String obligationStatus(long obligationId) {
        return jdbc.queryForObject(
                "SELECT status FROM post_award_obligations WHERE id = ?", String.class, obligationId);
    }



    private long createObligation(
            String token, long caseId, String awardJson, String fields, int expectedStatus)
            throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/cases/" + caseId + "/post-award-obligations")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{" + fields + ",\"awardId\":" + awardJson + "}"))
                .andExpect(status().is(expectedStatus))
                .andReturn();
        if (expectedStatus != 201) {
            return -1;
        }
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private long insertAward(long caseId) {
        long victim = jdbc.queryForObject(
                "INSERT INTO persons (case_id, full_name, created_at) VALUES (?, ?, now()) RETURNING id",
                Long.class, caseId, "Victim " + caseId);
        long computation = jdbc.queryForObject(
                "INSERT INTO compensation_computations"
                        + " (case_id, victim_person_id, case_type, items_json, total_amount, calculated_at)"
                        + " VALUES (?, ?, 'INJURY', '[]', 100, now()) RETURNING id",
                Long.class, caseId, victim);
        return jdbc.queryForObject(
                "INSERT INTO awards"
                        + " (case_id, computation_id, basis, awarded_amount, status, interest_amount,"
                        + " created_at_domain) VALUES (?, ?, 'CONSENT', 100, 'DRAFT', 0, now()) RETURNING id",
                Long.class, caseId, computation);
    }

    private void provisionIfAbsent(String username, String role) {
        boolean exists = userAdminService.listUsers().stream()
                .anyMatch(u -> u.username().value().equals(username));
        if (!exists) {
            userAdminService.provision(username, PASSWORD, username, username + "@example.test", role);
        }
    }

    private long userId(String username) {
        return userRepository.findByUsername(Username.of(username)).orElseThrow().id();
    }

    private long createCase(String token) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/cases")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firNumber\":\"POST/" + UUID.randomUUID().toString().substring(0, 8) + "\","
                                + "\"firDate\":\"2026-02-02\",\"policeStation\":\"POST Police Station\","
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
