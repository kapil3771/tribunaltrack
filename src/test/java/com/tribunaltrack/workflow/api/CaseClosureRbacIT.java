package com.tribunaltrack.workflow.api;

import static org.assertj.core.api.Assertions.assertThat;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.ObjectMapper;

/**
 * End-to-end proof of reasoned case closure and revival (Decision D) against real
 * PostgreSQL/Flyway and the full HTTP security stack: RBAC, source-state gates,
 * required evidence/order references, audit capture, and independence from award
 * status.
 */
@AutoConfigureMockMvc
class CaseClosureRbacIT extends PostgresIntegrationTest {

    private static final String CLERK = "clerk.closure";
    private static final String IO = "io.closure";
    private static final String IO2 = "io.closure2";
    private static final String PASSWORD = "closure-it-password-1";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserAdminService userAdminService;
    @Autowired private JdbcTemplate jdbc;

    @BeforeEach
    void seedUsers() {
        provisionIfAbsent(CLERK, "TRIBUNAL_CLERK");
        provisionIfAbsent(IO, "IO");
        provisionIfAbsent(IO2, "IO");
    }

    @Test
    void clerkClosesAndRevivesWithAuditAndAwardUntouched() throws Exception {
        String clerkToken = accessToken(CLERK);
        long caseId = createCase(accessToken(IO));
        long awardId = insertAward(caseId, "DEPOSIT_PENDING");
        setStatus(caseId, "COMPLIANCE_VERIFIED");

        mockMvc.perform(post("/api/v1/cases/" + caseId + "/closure")
                        .header("Authorization", "Bearer " + clerkToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"basis\":\"COMPLIANCE_COMPLETED\","
                                + "\"evidenceReference\":\"compliance report ref 42\","
                                + "\"reason\":\"deposit complied\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLOSED"));

        assertThat(caseStatus(caseId)).isEqualTo("CLOSED");
        assertThat(jdbc.queryForObject(
                "select closure_basis from cases where id=?", String.class, caseId))
                .isEqualTo("COMPLIANCE_COMPLETED");
        assertThat(jdbc.queryForObject(
                "select closure_evidence_reference from cases where id=?", String.class, caseId))
                .isEqualTo("compliance report ref 42");
        assertThat(jdbc.queryForObject(
                "select status_before_closure from cases where id=?", String.class, caseId))
                .isEqualTo("COMPLIANCE_VERIFIED");
        assertThat(jdbc.queryForObject("select closed_at from cases where id=?", Object.class, caseId))
                .isNotNull();
        assertThat(auditCount("CASE_CLOSED", caseId)).isGreaterThanOrEqualTo(1);
        assertThat(awardStatus(awardId)).isEqualTo("DEPOSIT_PENDING");

        mockMvc.perform(post("/api/v1/cases/" + caseId + "/revival")
                        .header("Authorization", "Bearer " + clerkToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"orderReference\":\"appeal order dated 2026-05-01\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLIANCE_VERIFIED"));

        assertThat(caseStatus(caseId)).isEqualTo("COMPLIANCE_VERIFIED");
        assertThat(jdbc.queryForObject(
                "select revival_order_reference from cases where id=?", String.class, caseId))
                .isEqualTo("appeal order dated 2026-05-01");
        assertThat(jdbc.queryForObject("select revived_at from cases where id=?", Object.class, caseId))
                .isNotNull();
        assertThat(auditCount("CASE_REVIVED", caseId)).isGreaterThanOrEqualTo(1);
        assertThat(awardStatus(awardId)).isEqualTo("DEPOSIT_PENDING");
    }

    @Test
    void stayedOnAppealClosureAllowedBeforeDisbursement() throws Exception {
        String clerkToken = accessToken(CLERK);
        long caseId = createCase(accessToken(IO));
        setStatus(caseId, "DISBURSEMENT_PENDING");

        mockMvc.perform(post("/api/v1/cases/" + caseId + "/closure")
                        .header("Authorization", "Bearer " + clerkToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"basis\":\"STAYED_ON_APPEAL\","
                                + "\"evidenceReference\":\"High Court stay order\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLOSED"));

        assertThat(caseStatus(caseId)).isEqualTo("CLOSED");
    }

    @Test
    void closureWithoutEvidenceIsRejected() throws Exception {
        String clerkToken = accessToken(CLERK);
        long caseId = createCase(accessToken(IO));
        setStatus(caseId, "COMPLIANCE_VERIFIED");

        mockMvc.perform(post("/api/v1/cases/" + caseId + "/closure")
                        .header("Authorization", "Bearer " + clerkToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"basis\":\"COMPLIANCE_COMPLETED\"}"))
                .andExpect(status().isBadRequest());

        assertThat(caseStatus(caseId)).isEqualTo("COMPLIANCE_VERIFIED");
    }

    @Test
    void closureFromInvalidStateIsRejected() throws Exception {
        String clerkToken = accessToken(CLERK);
        long caseId = createCase(accessToken(IO));

        mockMvc.perform(post("/api/v1/cases/" + caseId + "/closure")
                        .header("Authorization", "Bearer " + clerkToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"basis\":\"COMPLIANCE_COMPLETED\","
                                + "\"evidenceReference\":\"evidence\"}"))
                .andExpect(status().isConflict());

        assertThat(caseStatus(caseId)).isEqualTo("REGISTERED");
    }

    @Test
    void ioCannotCloseOrRevive() throws Exception {
        String clerkToken = accessToken(CLERK);
        String ioToken = accessToken(IO);
        long caseId = createCase(ioToken);
        setStatus(caseId, "COMPLIANCE_VERIFIED");

        mockMvc.perform(post("/api/v1/cases/" + caseId + "/closure")
                        .header("Authorization", "Bearer " + ioToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"basis\":\"COMPLIANCE_COMPLETED\","
                                + "\"evidenceReference\":\"evidence\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/cases/" + caseId + "/closure")
                        .header("Authorization", "Bearer " + clerkToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"basis\":\"COMPLIANCE_COMPLETED\","
                                + "\"evidenceReference\":\"evidence\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/cases/" + caseId + "/revival")
                        .header("Authorization", "Bearer " + ioToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"orderReference\":\"order\"}"))
                .andExpect(status().isForbidden());

        assertThat(caseStatus(caseId)).isEqualTo("CLOSED");
    }

    @Test
    void ioCannotReadOrMutateAnotherOfficersClosureState() throws Exception {
        long foreignCase = createCase(accessToken(IO2));
        setStatus(foreignCase, "COMPLIANCE_VERIFIED");
        String ioToken = accessToken(IO);

        // Read of another officer's workflow/closure state is denied.
        mockMvc.perform(get("/api/v1/cases/" + foreignCase + "/workflow")
                        .header("Authorization", "Bearer " + ioToken))
                .andExpect(status().isForbidden());

        // A cross-case closure attempt is denied and leaves the case unchanged.
        mockMvc.perform(post("/api/v1/cases/" + foreignCase + "/closure")
                        .header("Authorization", "Bearer " + ioToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"basis\":\"COMPLIANCE_COMPLETED\",\"evidenceReference\":\"forged\"}"))
                .andExpect(status().isForbidden());

        assertThat(caseStatus(foreignCase)).isEqualTo("COMPLIANCE_VERIFIED");
    }

    // --- helpers ------------------------------------------------------------

    private String caseStatus(long caseId) {
        return jdbc.queryForObject("select current_status from cases where id=?", String.class, caseId);
    }

    private String awardStatus(long awardId) {
        return jdbc.queryForObject("select status from awards where id=?", String.class, awardId);
    }

    private int auditCount(String action, long caseId) {
        return jdbc.queryForObject(
                "select count(*) from audit_logs where action = ? and record_id = ?",
                Integer.class, action, String.valueOf(caseId));
    }

    private void setStatus(long caseId, String status) {
        jdbc.update("update cases set current_status = ? where id = ?", status, caseId);
    }

    private long insertAward(long caseId, String status) {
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
                        + " created_at_domain) VALUES (?, ?, 'CONSENT', 100, ?, 0, now()) RETURNING id",
                Long.class, caseId, computation, status);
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
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firNumber\":\"CLOSE/" + UUID.randomUUID().toString().substring(0, 8) + "\","
                                + "\"firDate\":\"2026-02-02\",\"policeStation\":\"CLOSE Police Station\","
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
