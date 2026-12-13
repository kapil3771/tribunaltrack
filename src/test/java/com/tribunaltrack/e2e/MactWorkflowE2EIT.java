package com.tribunaltrack.e2e;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.tribunaltrack.identity.app.UserAdminService;
import com.tribunaltrack.identity.domain.repository.UserRepository;
import com.tribunaltrack.identity.domain.vo.Username;
import com.tribunaltrack.support.PostgresIntegrationTest;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.ObjectMapper;

/**
 * Patch G — end-to-end MACT workflow validation through the HTTP application
 * APIs against real PostgreSQL/Flyway. Exercises the longest legitimate path the
 * current domain supports: registration → statutory forms I–X (auto-advancing to
 * DAR_FILED) → Tribunal review → Form XI → award/deposit/disbursement → case
 * closure, plus the cross-module authorization boundaries.
 */
@AutoConfigureMockMvc
class MactWorkflowE2EIT extends PostgresIntegrationTest {

    private static final String IO = "e2e.io";
    private static final String CLERK = "e2e.clerk";
    private static final String INSURER = "e2e.insurer";
    private static final String INSURER2 = "e2e.insurer2";
    private static final String SLSA = "e2e.slsa";
    private static final String OWNER = "e2e.owner";
    private static final String CLAIMANT = "e2e.claimant";
    private static final String PASSWORD = "e2e-it-password-1";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserAdminService userAdminService;
    @Autowired private UserRepository userRepository;
    @Autowired private JdbcTemplate jdbc;

    @BeforeEach
    void seedUsers() {
        provision(IO, "IO");
        provision(CLERK, "TRIBUNAL_CLERK");
        provision(INSURER, "INSURANCE_OFFICER");
        provision(INSURER2, "INSURANCE_OFFICER");
        provision(SLSA, "SLSA_REP");
        provision(OWNER, "OWNER");
        provision(CLAIMANT, "CLAIMANT");
    }

    // ------------------------------------------------------------------ happy path

    @Test
    void fullLifecycleFromRegistrationToCaseClosureAndAwardDisbursement() throws Exception {
        String io = token(IO);
        String clerk = token(CLERK);
        String insurer = token(INSURER);
        String owner = token(OWNER);
        String claimantUser = token(CLAIMANT);

        long caseId = createCase(io);
        long victim = createPerson(io, caseId, "VICTIM", "Ravi Kumar");
        long claimant = createPerson(io, caseId, "CLAIMANT", "Ravi Kumar");
        long ownerPerson = createPerson(io, caseId, "OWNER", "Suresh Owner");
        verifyPerson(clerk, caseId, claimant);
        verifyPerson(clerk, caseId, ownerPerson);
        long vehicle = createVehicle(io, caseId, victim);
        long policy = createPolicy(io, caseId, vehicle, "POL-E2E-1");

        assign(clerk, caseId, INSURER, "INSURER", policy);
        assign(clerk, caseId, SLSA, "SLSA", null);
        assign(clerk, caseId, OWNER, "OWNER", null, ownerPerson);
        assign(clerk, caseId, CLAIMANT, "CLAIMANT", null, claimant);

        // Statutory forms I–X on their proper submitters: the IO files the
        // investigation forms (I, II, V, VII, VIII, IX, X), the assigned Owner
        // files III/IV, and the assigned Claimant files VI. Each submission
        // auto-advances the case where the transition is legal, ending at DAR_FILED.
        long formI = submitForm(io, caseId, "I", formBody("far"), null).id();
        MvcResult copies = mockMvc.perform(get("/api/v1/forms/" + formI + "/copies")
                        .header("Authorization", bearer(io)))
                .andExpect(status().isOk())
                .andReturn();
        var routedCopies = objectMapper.readTree(copies.getResponse().getContentAsString());
        assertThat(routedCopies.size()).isEqualTo(3);
        assertThat(routedCopies.get(0).get("recipientLabel").asText()).isEqualTo("Victim(s)");
        assertThat(routedCopies.get(1).get("recipientLabel").asText()).isEqualTo("Insurance Company");
        assertThat(routedCopies.get(2).get("recipientLabel").asText())
                .isEqualTo("State Legal Services Authority (SLSA)");
        for (int i = 0; i < routedCopies.size(); i++) {
            assertThat(routedCopies.get(i).get("status").asText()).isEqualTo("DELIVERED");
        }
        submitForm(io, caseId, "II", formBody("rights"), null);
        submitForm(owner, caseId, "III", formBody("driver"), null);
        submitForm(owner, caseId, "IV", formBody("owner"), null);
        submitForm(io, caseId, "V", formBody("iar"), null);
        submitForm(claimantUser, caseId, "VI", formBody("victim"), null);
        submitForm(io, caseId, "VIII", formBody("formVIII"), null);
        submitForm(io, caseId, "IX", formBody("formIX"), null);
        submitForm(io, caseId, "X", formBody("formX"), null);
        recordMilestone(clerk, caseId, "SECTION_173_REPORT", "section 173 report filed");
        mockMvc.perform(multipart("/api/v1/cases/" + caseId + "/documents")
                        .file(new MockMultipartFile("file", "section173.pdf", "application/pdf", "%PDF-1.4 synthetic section 173 report".getBytes()))
                        .param("category", "SECTION_173_REPORT").param("title", "Section 173 report")
                        .header("Authorization", bearer(io)))
                .andExpect(status().isOk());
        long formVii = submitForm(io, caseId, "VII", formBody("dar"), null).id();
        assertEquals("DAR_FILED", caseStatus(caseId));

        // Form XI before the Tribunal review is rejected and leaves no submission.
        mockMvc.perform(post("/api/v1/cases/" + caseId + "/forms/XI")
                        .header("Authorization", bearer(insurer))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(formBody("too-early", policy))))
                .andExpect(status().isConflict());
        assertEquals(0, count("select count(*) from form_submissions where case_id=? and form_number='XI'", caseId));

        transition(clerk, caseId, "TRIBUNAL_REVIEW", "Tribunal review of DAR complete");

        // Wrong policy for this insurer is denied with no side effect.
        long secondPolicy = createPolicy(io, caseId, vehicle, "POL-E2E-2");
        mockMvc.perform(post("/api/v1/cases/" + caseId + "/forms/XI")
                        .header("Authorization", bearer(insurer))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(formBody("wrong-policy", secondPolicy))))
                .andExpect(status().isForbidden());
        assertEquals(0, count("select count(*) from form_submissions where case_id=? and form_number='XI'", caseId));

        long formXi = submitForm(insurer, caseId, "XI", formBody("accepted offer", policy), policy).id();
        assertEquals("INSURER_DECISION", caseStatus(caseId));
        assertEquals(policy, jdbc.queryForObject(
                "select insurance_policy_id from form_submissions where id=?", Long.class, formXi));
        assertEquals(formVii, jdbc.queryForObject(
                "select id from form_submissions where case_id=? and form_number='VII'", Long.class, caseId));

        recordMilestone(clerk, caseId, "CLAIMANT_RESPONSE", "claimant responded");

        long computationSource = uploadDocument(io, caseId);
        long computation = createInjuryComputation(clerk, caseId, claimant, 50000, computationSource);
        long award = createAward(clerk, caseId, computation);
        transition(clerk, caseId, "CONSENT_AWARD", "recorded consent route");
        finalizeAward(clerk, caseId, award);
        configureProtection(clerk, award, 20000);

        // Existing finalized-award event advances the legal graph only after the review and gates pass.
        assertEquals("AWARDED", caseStatus(caseId));

        recordDeposit(clerk, award, 50000);
        allocate(clerk, award, claimant, 30000, 20000);
        assertEquals("DISBURSEMENT_PENDING", jdbc.queryForObject("select status from awards where id=?", String.class, award));
        long instrument = createMacadInstrument(clerk, award, 20000);

        // ---- DISB-001/002: payment evidence and reconciliation ----
        recordPayment(clerk, award, claimant, 30000, "UTR-E2E-1", uploadDocument(clerk, caseId));
        mockMvc.perform(post("/api/v1/awards/" + award + "/reconcile")
                        .header("Authorization", bearer(clerk)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.matchedCount").value(1))
                .andExpect(jsonPath("$.unmatchedCount").value(0));
        // A duplicate payment reference for the same award is rejected.
        mockMvc.perform(post("/api/v1/awards/" + award + "/payments")
                        .header("Authorization", bearer(clerk))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "recipientPersonId", claimant, "recipientName", "Ravi Kumar",
                                "amount", 1, "paidOn", "2026-03-16", "payer", "Insurer",
                                "paymentMethod", "NEFT", "paymentReference", "UTR-E2E-1"))))
                .andExpect(status().isBadRequest());

        // ---- MACAD-001/002/003: servicing, reconciliation, maturity/settlement ----
        recordMacadPayment(clerk, instrument, 1, 20000, "MACAD-UTR-1");
        mockMvc.perform(post("/api/v1/macad-instruments/" + instrument + "/reconcile")
                        .header("Authorization", bearer(clerk)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.matchedCount").value(1));
        mockMvc.perform(get("/api/v1/macad-instruments/" + instrument + "/maturity")
                        .header("Authorization", bearer(clerk)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullyPaid").value(true));
        mockMvc.perform(post("/api/v1/macad-instruments/" + instrument + "/settle")
                        .header("Authorization", bearer(clerk))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"settledOn\":\"2027-03-20\",\"note\":\"matured\"}"))
                .andExpect(status().isOk());

        transition(clerk, caseId, "DISBURSEMENT_PENDING", "funds deposited");
        transition(clerk, caseId, "COMPLIANCE_VERIFIED", "deposit complied");
        closeCase(clerk, caseId, "COMPLIANCE_COMPLETED", "compliance report filed", "matter closed");

        // ---- persisted outcomes ----
        assertEquals("CLOSED", caseStatus(caseId));
        assertEquals("DISBURSED", jdbc.queryForObject(
                "select status from awards where id=?", String.class, award));
        assertEquals("COMPLETE", jdbc.queryForObject(
                "select status from award_deposits where award_id=?", String.class, award));
        assertEquals(0, jdbc.queryForObject(
                "select amount from award_deposits where award_id=?", java.math.BigDecimal.class, award)
                .compareTo(new java.math.BigDecimal("50000.00")));
        assertEquals(20000, jdbc.queryForObject(
                "select protected_amount from macad_schemes where award_id=?", java.math.BigDecimal.class, award)
                .intValueExact());
        assertEquals(1, count("select count(*) from claimant_allocations where award_id=?", award));
        assertEquals(0, jdbc.queryForObject(
                "select released_amount + protected_amount from claimant_allocations where award_id=?",
                java.math.BigDecimal.class, award).compareTo(new java.math.BigDecimal("50000.00")));
        assertThat(jdbc.queryForObject("select claimant_person_id from claimant_allocations where award_id=?",
                Long.class, award)).isEqualTo(claimant);
        assertEquals(1, count("select count(*) from form_submissions where case_id=? and form_number='XI'", caseId));
        assertThat(count("select count(*) from audit_logs where action='AWARD_DISBURSED'")).isGreaterThanOrEqualTo(1);
        assertThat(count("select count(*) from audit_logs where action='FORM_SUBMITTED'")).isGreaterThanOrEqualTo(11);
        assertThat(count("select count(*) from audit_logs where action='CASE_STATUS_CHANGED'")).isGreaterThanOrEqualTo(1);
        assertThat(count("select count(*) from audit_logs where action='DISBURSEMENT_PAYMENT_RECORDED'"))
                .isGreaterThanOrEqualTo(1);
        assertThat(count("select count(*) from audit_logs where action='MACAD_MATURED_SETTLED'"))
                .isGreaterThanOrEqualTo(1);
    }

    // ------------------------------------------------ participant/document boundaries

    @Test
    void policyScopedDocumentIsolationAndParticipantRevocation() throws Exception {
        String io = token(IO);
        String clerk = token(CLERK);
        String insurer = token(INSURER);
        String insurer2 = token(INSURER2);
        String slsa = token(SLSA);

        long caseId = createCase(io);
        long person = createPerson(io, caseId, "VICTIM", "Doc Claimant");
        long vehicle = createVehicle(io, caseId, person);
        long policy1 = createPolicy(io, caseId, vehicle, "POL-DOC-1");
        long policy2 = createPolicy(io, caseId, vehicle, "POL-DOC-2");
        assign(clerk, caseId, INSURER, "INSURER", policy1);
        assign(clerk, caseId, INSURER2, "INSURER", policy2);
        long slsaParticipant = assign(clerk, caseId, SLSA, "SLSA", null);

        long documentId = uploadDocument(io, caseId);

        // Default visibility is OWNER_OVERSIGHT_ONLY: no participant may read it.
        mockMvc.perform(get("/api/v1/documents/" + documentId).header("Authorization", bearer(insurer)))
                .andExpect(status().isForbidden());

        // A participant cannot broaden visibility.
        mockMvc.perform(patch("/api/v1/documents/" + documentId + "/visibility")
                        .header("Authorization", bearer(insurer))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"visibility\":\"ASSIGNED_CASE_PARTICIPANTS\"}"))
                .andExpect(status().isForbidden());

        // Owner classifies it for the assigned policy.
        mockMvc.perform(patch("/api/v1/documents/" + documentId + "/visibility")
                        .header("Authorization", bearer(io))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"visibility\":\"ASSIGNED_INSURER_POLICY\",\"insurancePolicyId\":" + policy1 + "}"))
                .andExpect(status().isOk());
        assertEquals("ASSIGNED_INSURER_POLICY", jdbc.queryForObject(
                "select visibility from documents where id=?", String.class, documentId));
        assertEquals(policy1, jdbc.queryForObject(
                "select insurance_policy_id from documents where id=?", Long.class, documentId));

        mockMvc.perform(get("/api/v1/documents/" + documentId).header("Authorization", bearer(insurer)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/documents/" + documentId + "/versions/1/download")
                        .header("Authorization", bearer(insurer)))
                .andExpect(status().isOk());

        // Insurer assigned to another policy on the same case and the SLSA rep are denied.
        mockMvc.perform(get("/api/v1/documents/" + documentId + "/versions/1/download")
                        .header("Authorization", bearer(insurer2)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/documents/" + documentId).header("Authorization", bearer(slsa)))
                .andExpect(status().isForbidden());

        // Case-level participant visibility reaches both participant roles.
        mockMvc.perform(patch("/api/v1/documents/" + documentId + "/visibility")
                        .header("Authorization", bearer(io))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"visibility\":\"ASSIGNED_CASE_PARTICIPANTS\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/documents/" + documentId).header("Authorization", bearer(slsa)))
                .andExpect(status().isOk());

        // Revoking the SLSA assignment removes participant access immediately.
        mockMvc.perform(delete("/api/v1/cases/" + caseId + "/participants/" + slsaParticipant)
                        .header("Authorization", bearer(clerk)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));
        mockMvc.perform(get("/api/v1/documents/" + documentId).header("Authorization", bearer(slsa)))
                .andExpect(status().isForbidden());
        assertFalse(jdbc.queryForObject(
                "select revoked_at is null from case_participants where id=?", Boolean.class, slsaParticipant));
    }

    @Test
    void proceduralAppealAndEvidenceLifecycleWithIsolation() throws Exception {
        provision("e2e.io2", "IO");
        String io = token(IO);
        String clerk = token(CLERK);
        String otherIo = token("e2e.io2");

        long caseId = createCase(io);
        long victim = createPerson(io, caseId, "VICTIM", "Sunil Rao");

        // PROC-002 hearing, PROC-001 notice with service evidence.
        long hearing = scheduleHearing(clerk, caseId);
        long notice = createNotice(clerk, caseId, hearing);
        issueNotice(clerk, notice);
        serveNotice(clerk, notice);
        assertEquals("SERVED", jdbc.queryForObject(
                "select status from notices where id=?", String.class, notice));

        // PROC-004 reasoned order.
        long order = draftOrder(clerk, caseId, hearing);
        pronounceOrder(clerk, order);
        assertEquals("PRONOUNCED", jdbc.queryForObject(
                "select status from reasoned_orders where id=?", String.class, order));

        // PROC-005 evidence and examination.
        long evidence = recordEvidence(io, caseId, hearing);
        long examination = recordExamination(clerk, caseId, hearing, victim);
        assertEquals(1, count("select count(*) from evidence_records where id=?", evidence));
        assertEquals(1, count("select count(*) from examination_records where id=?", examination));

        // APL-001 appeal with an active stay, then lifted.
        long appeal = fileAppeal(clerk, caseId);
        admitAppeal(clerk, appeal);
        grantStay(clerk, appeal);
        mockMvc.perform(get("/api/v1/appeals/" + appeal).header("Authorization", bearer(clerk)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stayActive").value(true));
        liftStay(clerk, appeal);
        mockMvc.perform(get("/api/v1/appeals/" + appeal).header("Authorization", bearer(clerk)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stayActive").value(false));

        // Cross-case isolation: a different IO cannot read this case's procedural records.
        mockMvc.perform(get("/api/v1/notices/" + notice).header("Authorization", bearer(otherIo)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/hearings/" + hearing).header("Authorization", bearer(otherIo)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/appeals/" + appeal).header("Authorization", bearer(otherIo)))
                .andExpect(status().isForbidden());

        // Audit coverage for the procedural and appeal actions.
        assertThat(count("select count(*) from audit_logs where action='NOTICE_STATUS_CHANGED'"))
                .isGreaterThanOrEqualTo(2);
        assertThat(count("select count(*) from audit_logs where action='HEARING_SCHEDULED'"))
                .isGreaterThanOrEqualTo(1);
        assertThat(count("select count(*) from audit_logs where action='ORDER_STATUS_CHANGED'"))
                .isGreaterThanOrEqualTo(1);
        assertThat(count("select count(*) from audit_logs where action='APPEAL_STATUS_CHANGED'"))
                .isGreaterThanOrEqualTo(3);
    }

    // ------------------------------------------------------------------ helpers

    private void provision(String username, String role) {
        boolean exists = userAdminService.listUsers().stream()
                .anyMatch(u -> u.username().value().equals(username));
        if (!exists) {
            userAdminService.provision(username, PASSWORD, username, username + "@example.test", role);
        }
    }

    private long userId(String username) {
        return userRepository.findByUsername(Username.of(username)).orElseThrow().id();
    }

    private String token(String username) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("accessToken").asText();
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }

    private long createCase(String token) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("firNumber", "E2E/" + UUID.randomUUID().toString().substring(0, 8));
        body.put("firDate", "2026-02-02");
        body.put("policeStation", "E2E Police Station");
        body.put("section", "279 IPC");
        body.put("accidentDate", "2026-02-05");
        body.put("accidentPlace", "NH-48");
        body.put("natureOfAccident", "INJURY");
        return postCreated("/api/v1/cases", token, body);
    }

    private long createPerson(String token, long caseId, String role, String name) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("role", role);
        body.put("name", name);
        return postCreated("/api/v1/cases/" + caseId + "/stakeholders", token, body);
    }

    private long createVehicle(String token, long caseId, long personId) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("registrationNumber", "MH01AB1234");
        body.put("offending", true);
        body.put("driverPersonId", personId);
        body.put("ownerPersonId", personId);
        return postCreated("/api/v1/cases/" + caseId + "/vehicles", token, body);
    }

    private long createPolicy(String token, long caseId, long vehicleId, String policyNumber) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("vehicleId", vehicleId);
        body.put("policyNumber", policyNumber);
        body.put("period", "2025-04-01 to 2026-03-31");
        body.put("insurerName", "Example General Insurance");
        return postCreated("/api/v1/cases/" + caseId + "/insurance", token, body);
    }

    private long assign(String token, long caseId, String username, String participantRole, Long policyId)
            throws Exception {
        return assign(token, caseId, username, participantRole, policyId, null);
    }

    private long assign(String token, long caseId, String username, String participantRole, Long policyId,
                        Long personId)
            throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("userId", userId(username));
        body.put("participantRole", participantRole);
        if (policyId != null) {
            body.put("insurancePolicyId", policyId);
        }
        if (personId != null) {
            body.put("personId", personId);
        }
        MvcResult result = mockMvc.perform(post("/api/v1/cases/" + caseId + "/participants")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private void verifyPerson(String token, long caseId, long personId) throws Exception {
        mockMvc.perform(post("/api/v1/cases/" + caseId + "/stakeholders/persons/" + personId + "/verify")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationStatus").value("VERIFIED"));
    }

    private SubmitResult submitForm(String token, long caseId, String number, Map<String, Object> body, Long policyId)
            throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/cases/" + caseId + "/forms/" + number)
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isCreated())
                .andReturn();
        var node = objectMapper.readTree(result.getResponse().getContentAsString());
        var policyNode = node.get("insurancePolicyId");
        return new SubmitResult(node.get("id").asLong(),
                policyNode == null || policyNode.isNull() ? null : policyNode.asLong());
    }

    private static Map<String, Object> formBody(String note) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("payload", Map.of("note", note));
        return body;
    }

    private static Map<String, Object> formBody(String note, long policyId) {
        Map<String, Object> body = formBody(note);
        body.put("insurancePolicyId", policyId);
        return body;
    }

    private void recordMilestone(String token, long caseId, String milestone, String detail) throws Exception {
        Map<String, Object> body = Map.of("milestone", milestone, "detail", detail);
        mockMvc.perform(post("/api/v1/cases/" + caseId + "/workflow/milestones")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk());
    }

    private void transition(String token, long caseId, String target, String reason) throws Exception {
        Map<String, Object> body = Map.of("targetStatus", target, "reason", reason);
        mockMvc.perform(post("/api/v1/cases/" + caseId + "/workflow/transitions")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk());
    }

    private void closeCase(
            String token, long caseId, String basis, String evidenceReference, String reason)
            throws Exception {
        Map<String, Object> body = Map.of(
                "basis", basis, "evidenceReference", evidenceReference, "reason", reason);
        mockMvc.perform(post("/api/v1/cases/" + caseId + "/closure")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk());
    }

    private String caseStatus(long caseId) {
        return jdbc.queryForObject("select current_status from cases where id=?", String.class, caseId);
    }

    private long createInjuryComputation(String token, long caseId, long victimId, long amount, long source) throws Exception {
        Map<String, Object> body = Map.of("name", "E2E evidenced injury", "victimPersonId", victimId,
                "methodNote", "Sum of supplied treatment costs; no formula inferred", "inputs", List.of(Map.of(
                        "head", "TREATMENT_EXPENSES", "amount", amount, "basis", "EVIDENCE_LINKED", "explanation", "Synthetic supplied bill",
                        "documentId", source, "versionNumber", 1)));
        MvcResult result = mockMvc.perform(post("/api/v1/cases/" + caseId + "/compensation/scenarios")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private long createAward(String token, long caseId, long computationId) throws Exception {
        Map<String, Object> body = Map.of("computationId", computationId, "basis", "CONSENT", "reasons", "fair offer");
        MvcResult result = mockMvc.perform(post("/api/v1/cases/" + caseId + "/awards")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private void finalizeAward(String token, long caseId, long awardId) throws Exception {
        long source = uploadDocument(token, caseId);
        long order = postCreated("/api/v1/cases/" + caseId + "/orders", token, Map.of("orderType", "AWARD",
                "title", "Synthetic operative award", "orderDate", "2026-03-01", "reasonedText", "Supplied award with explicit zero interest decision"));
        patchOk("/api/v1/orders/" + order + "/pronounce", token, Map.of("pronouncedDate", "2026-03-01", "pronouncedBy", "Synthetic Tribunal"));
        patchOk("/api/v1/orders/" + order + "/certified-copy", token, Map.of("documentId", source));
        long review = postOk("/api/v1/awards/" + awardId + "/reviews", token, Map.of("expectedDraftRevision", 1, "decision", "APPROVE",
                "reviewNote", "Supplied source and principal reviewed", "assumptionsDecision", "No unresolved assumptions in synthetic source",
                "interestAmount", 0, "interestExplanation", "Explicit zero decision in supplied order", "orderDocumentId", source, "orderVersionNumber", 1));
        Map<String, Object> body = Map.of("awardDate", "2026-03-01", "interestAmount", 0, "expectedDraftRevision", 1, "reviewId", review);
        mockMvc.perform(patch("/api/v1/awards/" + awardId + "/finalize")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FINALIZED"));
    }

    private void configureProtection(String token, long awardId, long protectedAmount) throws Exception {
        Map<String, Object> body = Map.of("protectedAmount", protectedAmount, "instrument", "FDR");
        mockMvc.perform(post("/api/v1/awards/" + awardId + "/protection")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk());
    }

    private void recordDeposit(String token, long awardId, long amount) throws Exception {
        Map<String, Object> body = Map.of("amount", amount, "depositedAt", "2026-03-10");
        mockMvc.perform(post("/api/v1/awards/" + awardId + "/deposit")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETE"));
    }

    private void allocate(String token, long awardId, long claimantId, long released, long protectedAmount)
            throws Exception {
        Map<String, Object> body = Map.of(
                "claimantPersonId", claimantId,
                "releasedAmount", released,
                "protectedAmount", protectedAmount);
        mockMvc.perform(post("/api/v1/awards/" + awardId + "/disbursement")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(java.util.List.of(body))))
                .andExpect(status().isOk());
    }

    private long uploadDocument(String token, long caseId) throws Exception {
        byte[] pdf = "%PDF-1.4 e2e document".getBytes();
        MvcResult result = mockMvc.perform(multipart("/api/v1/cases/" + caseId + "/documents")
                        .file(new MockMultipartFile("file", "record.pdf", "application/pdf", pdf))
                        .param("category", "MEDICAL_RECORD")
                        .param("title", "Medical record")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("documentId").asLong();
    }

    private int count(String sql, Object... args) {
        return jdbc.queryForObject(sql, Integer.class, args);
    }

    private long postCreated(String path, String token, Map<String, Object> body) throws Exception {
        MvcResult result = mockMvc.perform(post(path)
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andReturn();
        if (result.getResponse().getStatus() != 201) {
            throw new AssertionError("POST " + path + " status=" + result.getResponse().getStatus()
                    + " body=" + result.getResponse().getContentAsString());
        }
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    // --------------------------------------------------- procedural / appeal / payment helpers

    private long scheduleHearing(String token, long caseId) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("purpose", "FIRST_HEARING");
        body.put("scheduledDate", "2026-04-01");
        body.put("scheduledTime", "11:00");
        body.put("location", "Court Room 1");
        return postCreated("/api/v1/cases/" + caseId + "/hearings", token, body);
    }

    private long createNotice(String token, long caseId, long hearingId) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("hearingId", hearingId);
        body.put("noticeType", "HEARING_NOTICE");
        body.put("addressee", "Example General Insurance");
        body.put("serviceMethod", "REGISTERED_POST");
        body.put("remarks", "Hearing intimation");
        return postCreated("/api/v1/cases/" + caseId + "/notices", token, body);
    }

    private void issueNotice(String token, long noticeId) throws Exception {
        patchOk("/api/v1/notices/" + noticeId + "/issue", token,
                Map.of("issuedDate", "2026-03-20"));
    }

    private void serveNotice(String token, long noticeId) throws Exception {
        patchOk("/api/v1/notices/" + noticeId + "/serve", token,
                Map.of("servedDate", "2026-03-25", "proofReference", "RPAD-E2E-1"));
    }

    private long draftOrder(String token, long caseId, long hearingId) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("hearingId", hearingId);
        body.put("orderType", "INTERIM");
        body.put("title", "Interim directions");
        body.put("orderDate", "2026-04-02");
        body.put("reasonedText", "The insurer shall deposit the award pending compliance.");
        return postCreated("/api/v1/cases/" + caseId + "/orders", token, body);
    }

    private void pronounceOrder(String token, long orderId) throws Exception {
        patchOk("/api/v1/orders/" + orderId + "/pronounce", token,
                Map.of("pronouncedDate", "2026-04-02", "pronouncedBy", "Presiding Officer"));
    }

    private long recordEvidence(String token, long caseId, long hearingId) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("hearingId", hearingId);
        body.put("evidenceType", "DOCUMENT");
        body.put("title", "Medical bills (exhibit P1)");
        body.put("exhibitMark", "P1");
        body.put("recordedOn", "2026-04-02");
        return postCreated("/api/v1/cases/" + caseId + "/evidence", token, body);
    }

    private long recordExamination(String token, long caseId, long hearingId, long personId)
            throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("hearingId", hearingId);
        body.put("examinationType", "PARTY");
        body.put("personId", personId);
        body.put("summary", "Examined the claimant on the accident and treatment.");
        body.put("conductedOn", "2026-04-02");
        return postCreated("/api/v1/cases/" + caseId + "/examinations", token, body);
    }

    private long fileAppeal(String token, long caseId) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("forum", "HIGH_COURT");
        body.put("appealNumber", "FA/123/2026");
        body.put("filedOn", "2026-05-01");
        body.put("appellant", "Example General Insurance");
        body.put("respondent", "Ravi Kumar");
        return postCreated("/api/v1/cases/" + caseId + "/appeals", token, body);
    }

    private void admitAppeal(String token, long appealId) throws Exception {
        patchOk("/api/v1/appeals/" + appealId + "/admit", token, Map.of());
    }

    private void grantStay(String token, long appealId) throws Exception {
        patchOk("/api/v1/appeals/" + appealId + "/stay", token,
                Map.of("grantedOn", "2026-05-02", "orderReference", "Stay order 1"));
    }

    private void liftStay(String token, long appealId) throws Exception {
        patchOk("/api/v1/appeals/" + appealId + "/stay/lift", token, Map.of("liftedOn", "2026-06-01"));
    }

    private void recordPayment(String token, long awardId, long personId, long amount, String reference, long source)
            throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("recipientPersonId", personId);
        body.put("recipientName", "Ravi Kumar");
        body.put("amount", amount);
        body.put("paidOn", "2026-03-15");
        body.put("payer", "Example General Insurance");
        body.put("paymentMethod", "NEFT");
        body.put("paymentReference", reference);
        body.put("evidenceDocumentId", source);
        body.put("evidenceVersionNumber", 1);
        postOk("/api/v1/awards/" + awardId + "/payments", token, body);
    }

    private long createMacadInstrument(String token, long awardId, long amount) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("orderReference", "MACAD order 1");
        body.put("instrument", "FDR");
        body.put("principalAmount", amount);
        body.put("openedOn", "2026-03-20");
        body.put("terms", java.util.List.of(Map.of(
                "sequenceNo", 1, "dueDate", "2027-03-20", "amount", amount, "description", "Maturity")));
        return postOk("/api/v1/awards/" + awardId + "/macad-instruments", token, body);
    }

    private void recordMacadPayment(String token, long instrumentId, int term, long amount, String reference)
            throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("termSequenceNo", term);
        body.put("amount", amount);
        body.put("paidOn", "2027-03-20");
        body.put("bank", "State Bank");
        body.put("bankReference", reference);
        postOk("/api/v1/macad-instruments/" + instrumentId + "/payments", token, body);
    }

    private void patchOk(String path, String token, Map<String, Object> body) throws Exception {
        mockMvc.perform(patch(path)
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk());
    }

    private long postOk(String path, String token, Map<String, Object> body) throws Exception {
        MvcResult result = mockMvc.perform(post(path)
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private record SubmitResult(long id, Long insurancePolicyId) {
    }
}
