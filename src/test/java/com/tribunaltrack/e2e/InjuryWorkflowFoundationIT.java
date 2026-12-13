package com.tribunaltrack.e2e;

import com.tribunaltrack.identity.app.UserAdminService;
import com.tribunaltrack.identity.domain.model.User;
import com.tribunaltrack.shared.security.pii.PiiCipher;
import com.tribunaltrack.support.PostgresIntegrationTest;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Actual GUI contracts, PostgreSQL persistence and current authorization on a non-reusable synthetic database. */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class InjuryWorkflowFoundationIT {
    @Container private static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("tribunaltrack_phase3_run1").withUsername("run1_test").withPassword("run1_test_only")
            .withReuse(false);
    @DynamicPropertySource static void properties(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        r.add("spring.datasource.username", POSTGRES::getUsername);
        r.add("spring.datasource.password", POSTGRES::getPassword);
        r.add("security.jwt.private-key-location", () -> "classpath:keys/test-private.pem");
        r.add("security.jwt.public-key-location", () -> "classpath:keys/test-public.pem");
        r.add("security.pii.encryption-key", () -> PostgresIntegrationTest.TEST_PII_ENCRYPTION_KEY);
        r.add("security.identity.rate-limit.enabled", () -> "false");
        r.add("app.documents.storage.type", () -> "memory");
        r.add("app.bootstrap.initial-user.enabled", () -> "false");
    }
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired JdbcTemplate jdbc;
    @Autowired UserAdminService accounts;
    @Autowired PiiCipher cipher;
    private String io, otherIo, clerk, owner, claimant, secondClaimant, insurer, slsa;
    private User ownerAccount, claimantAccount, secondClaimantAccount, insurerAccount, slsaAccount;
    private long caseId, ownerPerson, claimantPerson, vehicleId, policyId, sourceDocument;
    private static final String PASSWORD = "Run1-synthetic-password-1";

    @BeforeEach void fixture() throws Exception {
        assertThat(jdbc.queryForObject("select current_database()", String.class)).isEqualTo("tribunaltrack_phase3_run1");
        assertThat(POSTGRES.getMappedPort(5432)).isNotIn(5432, 55432);
        io = token(account("IO")); otherIo = token(account("IO")); clerk = token(account("TRIBUNAL_CLERK"));
        ownerAccount = account("OWNER"); claimantAccount = account("CLAIMANT"); secondClaimantAccount = account("CLAIMANT");
        insurerAccount = account("INSURANCE_OFFICER"); slsaAccount = account("SLSA_REP");
        owner = token(ownerAccount); claimant = token(claimantAccount); secondClaimant = token(secondClaimantAccount);
        insurer = token(insurerAccount); slsa = token(slsaAccount);
        caseId = createCase(io);
        ownerPerson = person(caseId, "OWNER", "Owner Driver"); claimantPerson = person(caseId, "CLAIMANT", "Injured Adult");
        send("POST", casePath("/stakeholders/persons/" + ownerPerson + "/roles"), io, Map.of("role", "DRIVER"), 201);
        send("POST", casePath("/stakeholders/persons/" + claimantPerson + "/roles"), io, Map.of("role", "VICTIM"), 201);
        verify(ownerPerson); verify(claimantPerson);
        vehicleId = send("POST", casePath("/vehicles"), io, Map.of("registrationNumber", "MH12AB1234", "offending", true,
                "ownerPersonId", ownerPerson, "driverPersonId", ownerPerson), 201).get("id").asLong();
        policyId = send("POST", casePath("/insurance"), io, Map.of("vehicleId", vehicleId, "policyNumber", "RUN1-" + UUID.randomUUID(),
                "period", "2026-01-01 to 2026-12-31", "insurerName", "Synthetic Insurance"), 201).get("id").asLong();
        assign(ownerAccount, "OWNER", ownerPerson, null); assign(claimantAccount, "CLAIMANT", claimantPerson, null);
        assign(insurerAccount, "INSURER", null, policyId); assign(slsaAccount, "SLSA", null, null);
        sourceDocument = document(caseId, "FORM_PDF");
        send("PATCH", "/api/v1/documents/" + sourceDocument + "/visibility", io,
                Map.of("visibility", "ASSIGNED_CASE_PARTICIPANTS"), 200);
    }

    @Test void completeInjuryHandoffPersistsAndReloadsOnProperRoles() throws Exception {
        send("PUT", casePath("/accident-details"), io, Map.of("severity", "GRIEVOUS", "collisionType", "REAR_END",
                "accidentSpot", "Synthetic junction", "initialObservation", "Recorded witness observations"), 200);
        send("PUT", casePath("/site-plan"), io, Map.of("preparationDate", "2026-10-23", "accidentLocation", "Synthetic junction",
                "numberOfLanes", 2, "detailedSitePlan", "Signed sketch in source record"), 200);
        send("POST", casePath("/mechanical-inspections"), io, Map.of("vehicleId", vehicleId, "inspectionDate", "2026-10-23",
                "inspectorName", "Synthetic Inspector", "pointOfImpact", "FRONT", "damageDescription", "Bumper dented",
                "findingsJson", "{\"narrative\":\"Brake and steering checked\"}"), 201);
        long hospital = send("POST", "/api/v1/hospitals", io, Map.of("name", "Synthetic Hospital"), 201).get("id").asLong();
        send("POST", casePath("/treatments"), io, Map.of("personId", claimantPerson, "hospitalId", hospital,
                "patientName", "Injured Adult", "patientAge", 34, "treatmentDate", "2026-10-23",
                "injuryDetails", "Leg fracture", "treatmentGiven", "Surgery", "doctorName", "Synthetic Doctor",
                "clinicalFindingsJson", "{\"narrative\":\"Fracture confirmed on scan\"}"), 201);
        send("POST", casePath("/verifications"), io, Map.of("vehicleId", vehicleId, "licenceVerified", true,
                "licenceVerificationRemarks", "Original licence checked by staff", "permitFitnessVerified", true,
                "permitFitnessRemarks", "Recorded document check"), 201);
        assertThat(read(casePath("/accident-details"), io).get("initialObservation").asText()).contains("witness");
        assertThat(read(casePath("/site-plan"), io).get("preparationDate").asText()).isEqualTo("2026-10-23");
        assertThat(read(casePath("/treatments"), io)).hasSize(1);
        assertThat(read(casePath("/mechanical-inspections"), io)).hasSize(1);
        assertThat(mapper.readTree(read(casePath("/treatments"), io).get(0).get("clinicalFindingsJson").asText())
                .get("narrative").asText()).isEqualTo("Fracture confirmed on scan");
        assertThat(mapper.readTree(read(casePath("/mechanical-inspections"), io).get(0).get("findingsJson").asText())
                .get("narrative").asText()).isEqualTo("Brake and steering checked");
        assertThat(read(casePath("/verifications"), io)).hasSize(1);
        guided("I", io, Map.of("accidentCircumstances", "Recorded accident particulars"), null);
        guided("II", io, Map.of("claimantPersonId", claimantPerson, "rightsDeliveredOn", "2026-10-23", "deliveredBy", "IO"), null);
        guided("III", owner, Map.of("vehicleId", vehicleId, "driverName", "Owner Driver"), null);
        guided("IV", owner, Map.of("vehicleId", vehicleId, "ownerName", "Owner Driver", "insurancePolicyId", policyId), null);
        guided("V", io, Map.of("investigationProgress", "Recorded progress"), null);
        long vi = guided("VI", claimant, Map.of("claimantPersonId", claimantPerson, "age", 34,
                "injuryDetails", "Fracture treated", "medicalExpenses", 12500.75), null);
        guided("VIII", io, Map.of("sceneFindings", "Scene inspected"), null);
        guided("IX", io, Map.of("vehicleId", vehicleId, "inspectorName", "Inspector", "mechanicalFindings", "Damage recorded"), null);
        guided("X", io, Map.of("vehicleId", vehicleId, "verificationMethod", "Original documents", "verificationFindings", "Staff checked"), null);
        milestone("SECTION_173_REPORT");
        // Even a recorded milestone cannot replace the stored report.
        send("POST", casePath("/forms/VII"), io, body("VII", Map.of("investigationConclusion", "DAR conclusion"), null), 409);
        assertThat(read(casePath("/workflow"), io).get("status").asText()).isEqualTo("VICTIM_FORMS_COLLECTED");
        document(caseId, "SECTION_173_REPORT");
        long dar = guided("VII", io, Map.of("investigationConclusion", "DAR conclusion"), null);
        assertThat(read(casePath("/workflow"), io).get("status").asText()).isEqualTo("DAR_FILED");
        send("POST", casePath("/forms/XI"), insurer, body("XI", Map.of("insurancePolicyId", policyId,
                "decision", "OFFER", "reasons", "Reasoned offer", "offeredAmount", 50000), policyId), 409);
        long hearing = send("POST", casePath("/hearings"), clerk, Map.of("purpose", "SCRUTINY", "scheduledDate", "2026-10-23",
                "location", "Synthetic Tribunal"), 201).get("id").asLong();
        send("PATCH", "/api/v1/hearings/" + hearing + "/held", clerk, Map.of("heldOn", "2026-10-23", "outcomeNotes", "DAR scrutinized"), 200);
        long order = send("POST", casePath("/orders"), clerk, Map.of("hearingId", hearing, "orderType", "DIRECTIONS",
                "title", "DAR review directions", "orderDate", "2026-10-23", "reasonedText", "Review complete; insurer to respond"), 201).get("id").asLong();
        send("PATCH", "/api/v1/orders/" + order + "/pronounce", clerk, Map.of("pronouncedDate", "2026-10-23", "pronouncedBy", "Tribunal"), 200);
        send("PATCH", "/api/v1/orders/" + order + "/certified-copy", clerk, Map.of("documentId", sourceDocument), 200);
        send("POST", casePath("/workflow/transitions"), clerk, Map.of("targetStatus", "TRIBUNAL_REVIEW", "reason", "DAR scrutinized"), 200);
        long xi = guided("XI", insurer, Map.of("insurancePolicyId", policyId, "decision", "OFFER", "reasons", "Reasoned offer", "offeredAmount", 50000), policyId);
        guided("XII", slsa, Map.of("claimantPersonId", claimantPerson, "victimImpact", "Recovery and income effects", "recommendations", "Recorded assessment"), null);
        assertThat(read(casePath("/workflow"), io).get("status").asText()).isEqualTo("INSURER_DECISION");
        assertThat(read("/api/v1/forms/" + xi + "/content", insurer).get("insurancePolicyId").asLong()).isEqualTo(policyId);
        assertThat(read("/api/v1/forms/" + vi + "/content", claimant).get("evidenceVersionNumber").asInt()).isEqualTo(1);
        assertThat(read(casePath("/hearings"), clerk).get(0).get("outcomeNotes").asText()).isEqualTo("DAR scrutinized");
        assertThat(read(casePath("/orders"), clerk).get(0).get("status").asText()).isEqualTo("CERTIFIED_COPY_ISSUED");
        JsonNode copies = read("/api/v1/copies/me", slsa);
        long darCopy = 0;
        for (JsonNode copy : copies) if (copy.get("formSubmissionId").asLong() == dar) darCopy = copy.get("id").asLong();
        assertThat(darCopy).isPositive();
        send("PATCH", "/api/v1/copies/" + darCopy + "/acknowledge", slsa, Map.of(), 200);
        mvc.perform(get("/api/v1/copies/" + darCopy + "/pdf").header("Authorization", bearer(slsa)))
                .andExpect(status().isOk()).andExpect(content().contentType(MediaType.APPLICATION_PDF));
        assertThat(jdbc.queryForObject("select count(*) from form_submissions where case_id=?", Integer.class, caseId)).isEqualTo(12);
    }

    @Test void findingsPersistAsJsonAndDuplicateInspectionPreservesOriginal() throws Exception {
        send("POST", casePath("/mechanical-inspections"), io,
                Map.of("vehicleId", vehicleId, "findingsJson", "unescaped narrative"), 400);
        send("POST", casePath("/mechanical-inspections"), io,
                Map.of("vehicleId", vehicleId, "findingsJson", "{} {}"), 400);
        long inspection = send("POST", casePath("/mechanical-inspections"), io,
                Map.of("vehicleId", vehicleId, "findingsJson", "{\"brakes\":\"working\"}"), 201).get("id").asLong();
        send("POST", casePath("/mechanical-inspections"), io, Map.of("vehicleId", vehicleId), 400);
        assertThat(read(casePath("/mechanical-inspections"), io)).hasSize(1);
        assertThat(read(casePath("/mechanical-inspections"), io).get(0).get("id").asLong()).isEqualTo(inspection);
        assertThat(jdbc.queryForObject("select findings_json->>'brakes' from mechanical_inspections where id=?",
                String.class, inspection)).isEqualTo("working");
        send("POST", casePath("/treatments"), io,
                Map.of("personId", claimantPerson, "clinicalFindingsJson", "{invalid}"), 400);
        send("POST", casePath("/treatments"), io, Map.of("personId", claimantPerson), 201);
        long treatment = send("POST", casePath("/treatments"), io,
                Map.of("personId", claimantPerson, "clinicalFindingsJson", "[\"xray\",\"fracture\"]"), 201).get("id").asLong();
        assertThat(read(casePath("/treatments"), io)).hasSize(2);
        assertThat(jdbc.queryForObject("select clinical_findings_json->>1 from treatment_records where id=?",
                String.class, treatment)).isEqualTo("fracture");
    }

    @Test void evidencedMilestoneRequiresDeadlineAuthorityAndPersistsWithoutAdvancingCase() throws Exception {
        Map<String, Object> event = Map.of("milestone", "SECTION_173_REPORT",
                "detail", "Recorded synthetic submission | Document #" + sourceDocument + ", version 1");
        send("POST", casePath("/workflow/milestones"), io, event, 403);
        send("POST", casePath("/workflow/milestones"), owner, event, 403);
        assertThat(read(casePath("/workflow/compliance"), io)).isEmpty();
        send("POST", casePath("/workflow/milestones"), clerk, event, 200);
        var recorded = read(casePath("/workflow/compliance"), io);
        assertThat(recorded).hasSize(1);
        assertThat(recorded.get(0).get("milestone").asText()).isEqualTo("SECTION_173_REPORT");
        assertThat(recorded.get(0).get("detail").asText()).contains("Document #" + sourceDocument);
        assertThat(read(casePath("/workflow"), io).get("status").asText()).isEqualTo("REGISTERED");
    }

    @Test void correctionsRetainIdentityHistoryAndBlockUntilReverified() throws Exception {
        Map<String,Object> correction = Map.of("name", "Corrected Owner Driver", "mobile", "9876543210",
                "reason", "Spelling discrepancy against original record", "evidenceDocumentId", sourceDocument);
        long linkId = read(casePath("/participants"), io).get(0).get("id").asLong();
        send("POST", casePath("/stakeholders/persons/" + ownerPerson + "/corrections"), otherIo, correction, 403);
        send("POST", casePath("/stakeholders/persons/" + ownerPerson + "/corrections"), owner, correction, 403);
        send("POST", casePath("/stakeholders/persons/" + ownerPerson + "/corrections"), io, correction, 200);
        mvc.perform(get(casePath("/forms/capture-context")).header("Authorization", bearer(owner))).andExpect(status().isForbidden());
        assertThat(jdbc.queryForObject("select count(*) from case_stakeholders where case_id=? and person_id=?", Integer.class, caseId, ownerPerson)).isEqualTo(2);
        assertThat(jdbc.queryForObject("select count(*) from case_participants where id=? and revoked_at is null", Integer.class, linkId)).isEqualTo(1);
        var history = jdbc.queryForMap("select before_value_json,after_value_json from audit_logs where action='STAKEHOLDER_CORRECTED' and record_id=?",
                String.valueOf(ownerPerson));
        String before = history.get("before_value_json").toString(); String after = history.get("after_value_json").toString();
        assertThat(before).doesNotContain("Owner Driver"); assertThat(after).doesNotContain("Corrected Owner");
        String beforeCipher = mapper.readTree(before).get("encrypted").asText();
        String afterCipher = mapper.readTree(after).get("encrypted").asText();
        assertThat(mapper.readTree(cipher.decrypt(beforeCipher, "stakeholder-correction:" + ownerPerson)).get("name").asText()).isEqualTo("Owner Driver");
        assertThat(mapper.readTree(cipher.decrypt(afterCipher, "stakeholder-correction:" + ownerPerson)).get("name").asText()).isEqualTo("Corrected Owner Driver");
        verify(ownerPerson);
        assertThat(read(casePath("/forms/capture-context"), owner).get("vehicles")).hasSize(1);
        send("DELETE", casePath("/participants/" + linkId), io, null, 200);
        assertThat(jdbc.queryForObject("select count(*) from case_participants where id=? and revoked_at is not null", Integer.class, linkId)).isEqualTo(1);
        mvc.perform(get(casePath("/forms/capture-context")).header("Authorization", bearer(owner))).andExpect(status().isForbidden());
    }

    @Test void captureContextAndNewReadsEnforceCaseAccountAndPolicyScope() throws Exception {
        mvc.perform(get(casePath("/forms/capture-context")).header("Authorization", bearer(otherIo))).andExpect(status().isForbidden());
        assertThat(read(casePath("/forms/capture-context"), insurer).get("policies")).hasSize(1);
        long otherPolicy = send("POST", casePath("/insurance"), io, Map.of("vehicleId", vehicleId,
                "policyNumber", "SECOND-" + UUID.randomUUID(), "insurerName", "Other insurer"), 201).get("id").asLong();
        assertThat(read(casePath("/forms/capture-context"), insurer).get("policies")).hasSize(1);
        assertThat(read(casePath("/forms/capture-context"), insurer).get("policies").get(0).get("id").asLong()).isNotEqualTo(otherPolicy);
        long form = guided("I", io, Map.of("accidentCircumstances", "Observed circumstances"), null);
        mvc.perform(get("/api/v1/forms/" + form + "/content").header("Authorization", bearer(otherIo))).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/forms/" + form + "/content").header("Authorization", bearer(owner))).andExpect(status().isForbidden());
        accounts.setEnabled(insurerAccount.id(), false);
        mvc.perform(get(casePath("/forms/capture-context")).header("Authorization", bearer(insurer))).andExpect(status().isUnauthorized());
    }

    @Test void rejectsForeignClaimantEvidencePolicyAndInvalidFieldsWithoutPersisting() throws Exception {
        guided("I", io, Map.of("accidentCircumstances", "Observed circumstances"), null);
        guided("II", io, Map.of("claimantPersonId", claimantPerson, "rightsDeliveredOn", "2026-10-23", "deliveredBy", "IO"), null);
        guided("III", owner, Map.of("vehicleId", vehicleId, "driverName", "Driver"), null);
        guided("IV", owner, Map.of("vehicleId", vehicleId, "ownerName", "Owner"), null);
        guided("V", io, Map.of("investigationProgress", "Recorded progress"), null);
        long otherPerson = person(caseId, "CLAIMANT", "Other Claimant"); verify(otherPerson);
        assign(secondClaimantAccount, "CLAIMANT", otherPerson, null);
        var scope = read(casePath("/forms/capture-context"), claimant).get("claimants");
        assertThat(scope).hasSize(1); assertThat(scope.get(0).get("id").asLong()).isEqualTo(claimantPerson);
        Map<String,Object> fields = new LinkedHashMap<>(Map.of("claimantPersonId", otherPerson, "age", 34, "injuryDetails", "Fracture"));
        send("POST", casePath("/forms/VI"), claimant, body("VI", fields, null), 400);
        fields.put("claimantPersonId", claimantPerson); fields.put("medicalExpenses", -1);
        send("POST", casePath("/forms/VI"), claimant, body("VI", fields, null), 400);
        fields.remove("medicalExpenses"); fields.put("evidenceDocumentId", document(createCase(io), "MEDICAL_RECORD"));
        send("POST", casePath("/forms/VI"), claimant, body("VI", fields, null), 400);
        fields.put("evidenceDocumentId", sourceDocument); fields.put("insurancePolicyId", Long.MAX_VALUE);
        send("POST", casePath("/forms/VI"), claimant, body("VI", fields, null), 400);
        assertThat(jdbc.queryForObject("select count(*) from form_submissions where case_id=? and form_number='VI'", Integer.class, caseId)).isZero();
        assertThat(read(casePath("/workflow"), io).get("status").asText()).isEqualTo("IAR_FILED");
    }

    @Test void typedSubmissionPinsEvidenceVersionAndCannotBeOverwritten() throws Exception {
        long form = guided("I", io, Map.of("accidentCircumstances", "Observed circumstances", "firNumber", "forged snapshot"), null);
        JsonNode first = read("/api/v1/forms/" + form + "/content", io);
        assertThat(first.get("firNumber").asText()).doesNotContain("forged");
        assertThat(first.get("evidenceVersionNumber").asInt()).isEqualTo(1);
        mvc.perform(multipart("/api/v1/documents/" + sourceDocument + "/versions")
                        .file(new MockMultipartFile("file", "revision.pdf", "application/pdf", "%PDF-1.4 synthetic revised source".getBytes(StandardCharsets.UTF_8)))
                        .header("Authorization", bearer(io))).andExpect(status().isOk());
        JsonNode reloaded = read("/api/v1/forms/" + form + "/content", io);
        assertThat(reloaded).isEqualTo(first);
        send("POST", casePath("/forms/I"), io, body("I", Map.of("accidentCircumstances", "changed"), null), 409);
        assertThat(jdbc.queryForObject("select count(*) from document_versions where document_id=?", Integer.class, sourceDocument)).isEqualTo(2);
        assertThat(jdbc.queryForObject("select count(*) from form_submissions where case_id=?", Integer.class, caseId)).isEqualTo(1);
    }

    private User account(String role) { return accounts.provision("run1." + UUID.randomUUID().toString().substring(0,12), PASSWORD,
            "Synthetic " + role, null, role); }
    private String token(User user) throws Exception { return send("POST", "/api/v1/auth/login", null,
            Map.of("username", user.username().value(), "password", PASSWORD), 200).get("accessToken").asText(); }
    private long createCase(String token) throws Exception { return send("POST", "/api/v1/cases", token,
            Map.of("firNumber", "RUN1/" + UUID.randomUUID(), "policeStation", "Synthetic station", "accidentDate", "2026-10-22",
                    "natureOfAccident", "INJURY", "accidentPlace", "Synthetic junction"), 201).get("id").asLong(); }
    private long person(long id, String role, String name) throws Exception { return send("POST", "/api/v1/cases/" + id + "/stakeholders", io,
            Map.of("role", role, "name", name), 201).get("id").asLong(); }
    private void verify(long id) throws Exception { send("POST", casePath("/stakeholders/persons/" + id + "/verify"), io, Map.of(), 200); }
    private void assign(User user, String role, Long person, Long policy) throws Exception {
        Map<String,Object> body = new LinkedHashMap<>(); body.put("userId",user.id());body.put("participantRole",role);
        if(person!=null)body.put("personId",person);if(policy!=null)body.put("insurancePolicyId",policy);
        send("POST",casePath("/participants"),io,body,201);
    }
    private long document(long id, String category) throws Exception {
        MvcResult result=mvc.perform(multipart("/api/v1/cases/"+id+"/documents")
                .file(new MockMultipartFile("file","source.pdf","application/pdf","%PDF-1.4 synthetic signed source".getBytes(StandardCharsets.UTF_8)))
                .param("category",category).param("title","Synthetic signed source")
                .header("Authorization",bearer(io))).andExpect(status().isOk()).andReturn();
        return mapper.readTree(result.getResponse().getContentAsString()).get("documentId").asLong();
    }
    private void milestone(String milestone) throws Exception { send("POST",casePath("/workflow/milestones"),clerk,
            Map.of("milestone",milestone,"detail","Recorded synthetic event"),200); }
    private long guided(String number,String token,Map<String,Object> fields,Long policy)throws Exception {
        return send("POST",casePath("/forms/"+number),token,body(number,fields,policy),201).get("id").asLong();
    }
    private Map<String,Object> body(String number,Map<String,Object> fields,Long policy) {
        Map<String,Object> payload=new LinkedHashMap<>();payload.put("captureVersion","injury-v1");
        payload.put("recordedOn","2026-10-23");payload.put("summary","Reviewed synthetic Form "+number);
        payload.put("evidenceDocumentId",sourceDocument);payload.putAll(fields);
        Map<String,Object> body=new LinkedHashMap<>();body.put("payload",payload);if(policy!=null)body.put("insurancePolicyId",policy);return body;
    }
    private JsonNode read(String path,String token)throws Exception {return send("GET",path,token,null,200);}
    private JsonNode send(String method,String path,String token,Object body,int expected)throws Exception {
        var request=request(org.springframework.http.HttpMethod.valueOf(method),path);
        if(token!=null)request.header("Authorization",bearer(token));
        if(body!=null)request.contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(body));
        MvcResult result=mvc.perform(request).andExpect(status().is(expected)).andReturn();
        String text=result.getResponse().getContentAsString();return text.isBlank()?null:mapper.readTree(text);
    }
    private String casePath(String suffix){return "/api/v1/cases/"+caseId+suffix;}
    private static String bearer(String token){return "Bearer "+token;}
}
