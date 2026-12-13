package com.tribunaltrack.compensation.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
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
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.ObjectMapper;

/**
 * End-to-end proof of the MACAD/Form XIX instrument and schedule foundation
 * (Decision C, first phase) against real PostgreSQL/Flyway and the full HTTP
 * security stack: persistence, ordered schedule, award/case consistency,
 * RBAC, audit capture, and legacy award-protection compatibility.
 */
@AutoConfigureMockMvc
class MacadInstrumentRbacIT extends PostgresIntegrationTest {

    private static final String CLERK = "clerk.macad";
    private static final String IO = "io.macad";
    private static final String IO2 = "io.macad2";
    private static final String PASSWORD = "macad-it-password-1";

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
    void clerkRecordsInstrumentAndScheduleWithAuditAndLegacyProtectionStillWorks() throws Exception {
        String clerkToken = accessToken(CLERK);
        long caseId = createCase(accessToken(IO));
        long awardId = insertAward(caseId, "FINALIZED");

        MvcResult result = mockMvc.perform(post("/api/v1/awards/" + awardId + "/macad-instruments")
                        .header("Authorization", "Bearer " + clerkToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(instrumentBody()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.terms.length()").value(3))
                .andExpect(jsonPath("$.awardId").value(awardId))
                .andReturn();
        long instrumentId = objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();

        assertThat(jdbc.queryForObject(
                "select count(*) from macad_instruments where id=? and case_id=? and award_id=?",
                Integer.class, instrumentId, caseId, awardId)).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "select principal_amount from macad_instruments where id=?",
                java.math.BigDecimal.class, instrumentId)).isEqualByComparingTo("50000.00");
        assertThat(jdbc.queryForObject(
                "select count(*) from macad_instrument_terms where instrument_id=?",
                Integer.class, instrumentId)).isEqualTo(3);
        assertThat(jdbc.queryForObject(
                "select sequence_no from macad_instrument_terms where instrument_id=? order by sequence_no limit 1",
                Integer.class, instrumentId)).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "select count(*) from audit_logs where action='MACAD_INSTRUMENT_RECORDED' and record_id=?",
                Integer.class, String.valueOf(instrumentId))).isGreaterThanOrEqualTo(1);

        mockMvc.perform(get("/api/v1/awards/" + awardId + "/macad-instruments")
                        .header("Authorization", "Bearer " + clerkToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        // Legacy award-protection configuration still works alongside the new instrument.
        mockMvc.perform(post("/api/v1/awards/" + awardId + "/protection")
                        .header("Authorization", "Bearer " + clerkToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"protectedAmount\":50,\"instrument\":\"Fixed deposit\"}"))
                .andExpect(status().isOk());
        assertThat(jdbc.queryForObject(
                "select count(*) from macad_schemes where award_id=?",
                Integer.class, awardId)).isEqualTo(1);
    }

    @Test
    void ioCanReadOwnCaseButCannotManageInstruments() throws Exception {
        String ioToken = accessToken(IO);
        long caseId = createCase(ioToken);
        long awardId = insertAward(caseId, "FINALIZED");

        mockMvc.perform(get("/api/v1/awards/" + awardId + "/macad-instruments")
                        .header("Authorization", "Bearer " + ioToken))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/awards/" + awardId + "/macad-instruments")
                        .header("Authorization", "Bearer " + ioToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(instrumentBody()))
                .andExpect(status().isForbidden());
    }

    @Test
    void ioCannotReadAnotherOfficersInstrumentList() throws Exception {
        long otherCase = createCase(accessToken(IO2));
        long otherAward = insertAward(otherCase, "FINALIZED");

        mockMvc.perform(get("/api/v1/awards/" + otherAward + "/macad-instruments")
                        .header("Authorization", "Bearer " + accessToken(IO)))
                .andExpect(status().isForbidden());
    }

    @Test
    void crossCaseAwardReferenceRejectedByDatabase() throws Exception {
        long caseA = createCase(accessToken(IO));
        long caseB = createCase(accessToken(IO2));
        long awardOnB = insertAward(caseB, "FINALIZED");

        assertThatThrownBy(() -> jdbc.update(
                        "INSERT INTO macad_instruments (case_id, award_id, order_reference, instrument, principal_amount)"
                                + " VALUES (?, ?, 'order', 'Fixed deposit', 100)",
                        caseA, awardOnB))
                .isInstanceOf(DataIntegrityViolationException.class);

        jdbc.update("INSERT INTO macad_instruments (case_id, award_id, order_reference, instrument, principal_amount)"
                        + " VALUES (?, ?, 'order', 'Fixed deposit', 100)",
                caseB, awardOnB);
    }

    @Test
    void invalidScheduleOrderingIsRejected() throws Exception {
        String clerkToken = accessToken(CLERK);
        long caseId = createCase(accessToken(IO));
        long awardId = insertAward(caseId, "FINALIZED");

        mockMvc.perform(post("/api/v1/awards/" + awardId + "/macad-instruments")
                        .header("Authorization", "Bearer " + clerkToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"orderReference\":\"order\",\"instrument\":\"Fixed deposit\","
                                + "\"principalAmount\":50000,\"terms\":["
                                + "{\"sequenceNo\":2,\"dueDate\":\"2026-08-01\",\"amount\":10000},"
                                + "{\"sequenceNo\":1,\"dueDate\":\"2026-07-01\",\"amount\":10000}]}"))
                .andExpect(status().isBadRequest());

        assertThat(jdbc.queryForObject(
                "select count(*) from macad_instruments where award_id=?",
                Integer.class, awardId)).isZero();
    }

    @Test
    void unknownAwardIsNotFound() throws Exception {
        mockMvc.perform(post("/api/v1/awards/99999999/macad-instruments")
                        .header("Authorization", "Bearer " + accessToken(CLERK))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(instrumentBody()))
                .andExpect(status().isNotFound());
    }

    @Test
    void ioCannotReadAnotherOfficersAward() throws Exception {
        long otherCase = createCase(accessToken(IO2));
        long otherAward = insertAward(otherCase, "FINALIZED");

        mockMvc.perform(get("/api/v1/awards/" + otherAward)
                        .header("Authorization", "Bearer " + accessToken(IO)))
                .andExpect(status().isForbidden());
    }

    // --- helpers ------------------------------------------------------------

    private String instrumentBody() {
        return "{\"orderReference\":\"Tribunal order dated 2026-06-01\","
                + "\"instrument\":\"Fixed deposit\"," 
                + "\"principalAmount\":50000,\"openedOn\":\"2026-06-02\",\"terms\":["
                + "{\"sequenceNo\":1,\"dueDate\":\"2026-07-01\",\"amount\":20000,\"description\":\"Instalment 1\"},"
                + "{\"sequenceNo\":2,\"dueDate\":\"2026-08-01\",\"amount\":20000},"
                + "{\"sequenceNo\":3,\"dueDate\":\"2026-09-01\",\"amount\":10000}]}";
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
                        .content("{\"firNumber\":\"MACAD/" + UUID.randomUUID().toString().substring(0, 8) + "\","
                                + "\"firDate\":\"2026-02-02\",\"policeStation\":\"MACAD Police Station\","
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
