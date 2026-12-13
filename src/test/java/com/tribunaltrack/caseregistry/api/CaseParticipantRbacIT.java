package com.tribunaltrack.caseregistry.api;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.tribunaltrack.identity.app.UserAdminService;
import com.tribunaltrack.caseregistry.domain.model.CaseStakeholder;
import com.tribunaltrack.caseregistry.domain.model.Person;
import com.tribunaltrack.caseregistry.domain.repository.CaseStakeholderRepository;
import com.tribunaltrack.caseregistry.domain.repository.PersonRepository;
import com.tribunaltrack.caseregistry.domain.vo.PersonName;
import com.tribunaltrack.caseregistry.domain.vo.StakeholderRole;
import com.tribunaltrack.identity.domain.repository.UserRepository;
import com.tribunaltrack.identity.domain.vo.Username;
import com.tribunaltrack.support.PostgresIntegrationTest;
import java.util.UUID;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.ObjectMapper;

/**
 * End-to-end RBAC proof for Patch E0 against real PostgreSQL/Flyway and the full
 * HTTP security stack: explicit participant assignment (V12) grants a linked
 * insurer/SLSA representative case access and form submission, refuses unlinked
 * cases, and cannot be self-granted.
 */
@AutoConfigureMockMvc
class CaseParticipantRbacIT extends PostgresIntegrationTest {

    private static final String IO = "io.part";
    private static final String OTHER_IO = "io.part.other";
    private static final String CLERK = "clerk.part";
    private static final String INSURER = "ins.part";
    private static final String SLSA = "slsa.part";
    private static final String OWNER = "owner.part";
    private static final String CLAIMANT = "claimant.part";
    private static final String PASSWORD = "participant-it-password-1";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserAdminService userAdminService;
    @Autowired private UserRepository userRepository;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PersonRepository personRepository;
    @Autowired private CaseStakeholderRepository stakeholderRepository;

    @BeforeEach
    void seedUsers() {
        provisionIfAbsent(IO, "IO");
        provisionIfAbsent(OTHER_IO, "IO");
        provisionIfAbsent(CLERK, "TRIBUNAL_CLERK");
        provisionIfAbsent(INSURER, "INSURANCE_OFFICER");
        provisionIfAbsent(SLSA, "SLSA_REP");
        provisionIfAbsent(OWNER, "OWNER");
        provisionIfAbsent(CLAIMANT, "CLAIMANT");
    }

    @Test
    void assignedInsurerReadsCaseAndReachesFormXiGate() throws Exception {
        String ioToken = accessToken(IO);
        long caseId = createCase(ioToken);
        long policyId = createPolicy(ioToken, caseId);

        String clerkToken = accessToken(CLERK);
        mockMvc.perform(post("/api/v1/cases/" + caseId + "/participants")
                        .header("Authorization", "Bearer " + clerkToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":" + userId(INSURER)
                                + ",\"participantRole\":\"INSURER\",\"insurancePolicyId\":" + policyId + "}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", notNullValue()))
                .andExpect(jsonPath("$.active").value(true));

        String insurerToken = accessToken(INSURER);
        mockMvc.perform(get("/api/v1/cases/" + caseId).header("Authorization", "Bearer " + insurerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(caseId));

        // Patch E1 read scoping: the assigned insurer sees only its own policy
        // and can read case-level vehicles.
        mockMvc.perform(get("/api/v1/cases/" + caseId + "/insurance")
                        .header("Authorization", "Bearer " + insurerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(policyId));
        mockMvc.perform(get("/api/v1/cases/" + caseId + "/vehicles")
                        .header("Authorization", "Bearer " + insurerToken))
                .andExpect(status().isOk());
        // Patch E3: the assigned insurer may list documents, but only ones whose
        // stored visibility is participant-visible. This case has none, so the
        // scoped result is empty rather than a blanket 403 or a leak.
        mockMvc.perform(get("/api/v1/cases/" + caseId + "/documents")
                        .header("Authorization", "Bearer " + insurerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        // Assigned to the policy: authorization passes and the request reaches the
        // workflow gate, which denies Form XI until the DAR review (409, not 403).
        mockMvc.perform(post("/api/v1/cases/" + caseId + "/forms/XI")
                        .header("Authorization", "Bearer " + insurerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"payload\":{\"offer\":\"x\"},\"insurancePolicyId\":" + policyId + "}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));

        // Assigned to a different policy: denied.
        mockMvc.perform(post("/api/v1/cases/" + caseId + "/forms/XI")
                        .header("Authorization", "Bearer " + insurerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"payload\":{\"offer\":\"x\"},\"insurancePolicyId\":" + (policyId + 1) + "}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void unassignedInsurerCannotReadCase() throws Exception {
        String ioToken = accessToken(IO);
        long caseId = createCase(ioToken);

        mockMvc.perform(get("/api/v1/cases/" + caseId)
                        .header("Authorization", "Bearer " + accessToken(INSURER)))
                .andExpect(status().isForbidden());
    }

    @Test
    void assignedSlsaRepReachesFormXiiGate() throws Exception {
        String ioToken = accessToken(IO);
        long caseId = createCase(ioToken);

        String slsaToken = accessToken(SLSA);
        mockMvc.perform(post("/api/v1/cases/" + caseId + "/forms/XII")
                        .header("Authorization", "Bearer " + slsaToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"payload\":{\"report\":\"x\"}}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/cases/" + caseId + "/participants")
                        .header("Authorization", "Bearer " + accessToken(CLERK))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":" + userId(SLSA)
                                + ",\"participantRole\":\"SLSA\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/cases/" + caseId + "/forms/XII")
                        .header("Authorization", "Bearer " + slsaToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"payload\":{\"report\":\"x\"}}"))
                .andExpect(status().isConflict());
    }

    @Test
    void participantsCannotAssignThemselves() throws Exception {
        String ioToken = accessToken(IO);
        long caseId = createCase(ioToken);
        long policyId = createPolicy(ioToken, caseId);

        // V29 grants IO PARTICIPANT_ASSIGN, so only the non-assigner participants
        // are probed here; IO's own scoped assignment is covered separately.
        for (String token : new String[] {accessToken(INSURER), accessToken(SLSA)}) {
            mockMvc.perform(post("/api/v1/cases/" + caseId + "/participants")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"userId\":" + userId(INSURER)
                                    + ",\"participantRole\":\"INSURER\",\"insurancePolicyId\":" + policyId + "}"))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void ioIssuesActivationForOwnCaseAndStakeholderActivatesOnce() throws Exception {
        String ioToken = accessToken(IO);
        long caseId = createCase(ioToken);
        long personId = verifiedPerson(caseId, StakeholderRole.OWNER, "Activation Owner");
        String username = "owner.act." + UUID.randomUUID().toString().substring(0, 8);

        MvcResult issued = mockMvc.perform(post("/api/v1/cases/" + caseId + "/stakeholder-activations")
                        .header("Authorization", "Bearer " + ioToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"personId\":" + personId + ",\"username\":\"" + username + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.participantRole").value("OWNER"))
                .andExpect(jsonPath("$.code", notNullValue()))
                .andReturn();
        String code = objectMapper.readTree(issued.getResponse().getContentAsString()).get("code").asText();

        mockMvc.perform(post("/api/v1/stakeholder-activations/activate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"" + code + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(username))
                .andExpect(jsonPath("$.participantRole").value("OWNER"))
                .andExpect(jsonPath("$.caseId").value(caseId));

        // The new account can sign in and reads exactly the assigned case.
        mockMvc.perform(get("/api/v1/cases/" + caseId)
                        .header("Authorization", "Bearer " + accessToken(username)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(caseId));

        // The code is single-use.
        mockMvc.perform(post("/api/v1/stakeholder-activations/activate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"" + code + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void ioAssignsStakeholdersOnlyOnCasesItCanManage() throws Exception {
        String ioToken = accessToken(IO);
        long ownCase = createCase(ioToken);
        long ownerPerson = verifiedPerson(ownCase, StakeholderRole.OWNER, "Assigned Owner");

        // V29: the IO that registered a case may assign verified Owner/Claimant
        // accounts to it.
        mockMvc.perform(post("/api/v1/cases/" + ownCase + "/participants")
                        .header("Authorization", "Bearer " + ioToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":" + userId(OWNER) + ",\"participantRole\":\"OWNER\","
                                + "\"personId\":" + ownerPerson + "}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.participantRole").value("OWNER"))
                .andExpect(jsonPath("$.verificationStatus").value("VERIFIED"))
                .andExpect(jsonPath("$.caseId").value(ownCase));

        // A case registered by the Tribunal Clerk is outside the IO's record
        // scope: PARTICIPANT_ASSIGN must not become cross-case access.
        long foreignCase = createCase(accessToken(OTHER_IO));
        mockMvc.perform(post("/api/v1/cases/" + foreignCase + "/participants")
                        .header("Authorization", "Bearer " + ioToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":" + userId(CLAIMANT) + ",\"participantRole\":\"CLAIMANT\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void clerkAssignsOwnerAndClaimantScopedToTheirCase() throws Exception {
        String ioToken = accessToken(IO);
        long caseA = createCase(ioToken);
        long caseB = createCase(ioToken);
        String clerkToken = accessToken(CLERK);
        long ownerId = userId(OWNER);
        long claimantId = userId(CLAIMANT);
        long ownerPerson = verifiedPerson(caseA, StakeholderRole.OWNER, "Case A Owner");
        long claimantPerson = verifiedPerson(caseA, StakeholderRole.CLAIMANT, "Case A Claimant");

        mockMvc.perform(post("/api/v1/cases/" + caseA + "/participants")
                        .header("Authorization", "Bearer " + clerkToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":" + ownerId + ",\"participantRole\":\"OWNER\","
                                + "\"personId\":" + ownerPerson + "}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.participantRole").value("OWNER"))
                .andExpect(jsonPath("$.caseId").value(caseA))
                .andExpect(jsonPath("$.active").value(true));

        mockMvc.perform(post("/api/v1/cases/" + caseA + "/participants")
                        .header("Authorization", "Bearer " + clerkToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":" + claimantId + ",\"participantRole\":\"CLAIMANT\","
                                + "\"personId\":" + claimantPerson + "}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.participantRole").value("CLAIMANT"))
                .andExpect(jsonPath("$.caseId").value(caseA))
                .andExpect(jsonPath("$.active").value(true));

        // Persisted against the selected case only.
        Integer onA = jdbc.queryForObject(
                "select count(*) from case_participants where case_id=? and revoked_at is null"
                        + " and user_id in (?, ?)",
                Integer.class, caseA, ownerId, claimantId);
        org.assertj.core.api.Assertions.assertThat(onA).isEqualTo(2);
        Integer onB = jdbc.queryForObject(
                "select count(*) from case_participants where case_id=? and user_id in (?, ?)",
                Integer.class, caseB, ownerId, claimantId);
        org.assertj.core.api.Assertions.assertThat(onB).isZero();

        // Assigned stakeholders may read their case but not an unrelated one.
        String ownerToken = accessToken(OWNER);
        mockMvc.perform(get("/api/v1/cases/" + caseA).header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/cases/" + caseB).header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void ioRegistersUnverifiedRecordAndExplicitlyVerifiesBeforeAssignment() throws Exception {
        String ioToken = accessToken(IO);
        long caseId = createCase(ioToken);
        String aadhaar = "234567890123";

        MvcResult created = mockMvc.perform(post("/api/v1/cases/" + caseId + "/stakeholders")
                        .header("Authorization", "Bearer " + ioToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"OWNER\",\"name\":\"Fresh Owner\",\"mobile\":\"9876543210\","
                                + "\"aadhaar\":\"" + aadhaar + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.verificationStatus").value("UNVERIFIED"))
                .andReturn();
        long personId = objectMapper.readTree(created.getResponse().getContentAsString())
                .get("id").asLong();

        // A different IO cannot verify a record outside their case scope.
        mockMvc.perform(post("/api/v1/cases/" + caseId + "/stakeholders/persons/" + personId + "/verify")
                        .header("Authorization", "Bearer " + accessToken(OTHER_IO)))
                .andExpect(status().isForbidden());

        // Unverified records cannot back a verified participant assignment.
        mockMvc.perform(post("/api/v1/cases/" + caseId + "/participants")
                        .header("Authorization", "Bearer " + ioToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":" + userId(OWNER) + ",\"participantRole\":\"OWNER\","
                                + "\"personId\":" + personId + "}"))
                .andExpect(status().isBadRequest());

        // Unverified records cannot receive an activation code.
        mockMvc.perform(post("/api/v1/cases/" + caseId + "/stakeholder-activations")
                        .header("Authorization", "Bearer " + ioToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"personId\":" + personId + ",\"username\":\"unverified.owner\"}"))
                .andExpect(status().isBadRequest());

        // V31 permits the owning IO to explicitly verify the record.
        mockMvc.perform(post("/api/v1/cases/" + caseId + "/stakeholders/persons/" + personId + "/verify")
                        .header("Authorization", "Bearer " + ioToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationStatus").value("VERIFIED"))
                .andExpect(jsonPath("$.verifiedAt", notNullValue()));

        // Now the verified record may be assigned.
        mockMvc.perform(post("/api/v1/cases/" + caseId + "/participants")
                        .header("Authorization", "Bearer " + ioToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":" + userId(OWNER) + ",\"participantRole\":\"OWNER\","
                                + "\"personId\":" + personId + "}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.verificationStatus").value("VERIFIED"));

        // A second record with the same Aadhaar on the same case is rejected.
        mockMvc.perform(post("/api/v1/cases/" + caseId + "/stakeholders")
                        .header("Authorization", "Bearer " + ioToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"CLAIMANT\",\"name\":\"Duplicate Person\","
                                + "\"aadhaar\":\"" + aadhaar + "\"}"))
                .andExpect(status().isBadRequest());

        // An unrelated IO cannot register a stakeholder on this case.
        mockMvc.perform(post("/api/v1/cases/" + caseId + "/stakeholders")
                        .header("Authorization", "Bearer " + accessToken(OTHER_IO))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"CLAIMANT\",\"name\":\"Cross Case Claimant\"}"))
                .andExpect(status().isForbidden());
    }

    /**
     * Patch E2 — V13's composite FK {@code (insurance_policy_id, case_id)} proves
     * a Form XI submission's policy belongs to the same case. The service rejects
     * this first, so exercise the database constraint directly: a policy on
     * another case must not be persistable against this case.
     */
    @Test
    void formXiPolicyMustBelongToTheSameCase() throws Exception {
        String ioToken = accessToken(IO);
        long caseA = createCase(ioToken);
        long caseB = createCase(ioToken);
        long policyOnB = createPolicy(ioToken, caseB);

        assertThatThrownBy(() -> jdbc.update(
                        "INSERT INTO form_submissions (case_id, form_number, payload_json, submitted_by,"
                                + " submitted_at, status, insurance_policy_id)"
                                + " VALUES (?, 'XI', '{}'::jsonb, ?, now(), 'SUBMITTED', ?)",
                        caseA, userId(IO), policyOnB))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    /**
     * Patch E3 — V14's document visibility constraints: a policy-scoped document
     * must reference a policy on the same case, must carry a policy, and only
     * policy scope may carry one.
     */
    @Test
    void documentPolicyScopeConstraints() throws Exception {
        String ioToken = accessToken(IO);
        long caseA = createCase(ioToken);
        long caseB = createCase(ioToken);
        long policyOnA = createPolicy(ioToken, caseA);
        long policyOnB = createPolicy(ioToken, caseB);
        long uploader = userId(IO);
        String insert = "INSERT INTO documents (case_id, document_category, title, uploaded_by,"
                + " status, latest_version_no, created_at_domain, visibility, insurance_policy_id)"
                + " VALUES (?, 'MEDICAL_RECORD', 'Doc', ?, 'AVAILABLE', 1, now(), ?, ?)";

        // Cross-case policy reference is rejected by the composite FK.
        assertThatThrownBy(() -> jdbc.update(insert,
                        caseA, uploader, "ASSIGNED_INSURER_POLICY", policyOnB))
                .isInstanceOf(DataIntegrityViolationException.class);
        // Policy scope without a policy is rejected by the check constraint.
        assertThatThrownBy(() -> jdbc.update(insert,
                        caseA, uploader, "ASSIGNED_INSURER_POLICY", null))
                .isInstanceOf(DataIntegrityViolationException.class);
        // A non-policy scope must not carry a policy.
        assertThatThrownBy(() -> jdbc.update(insert,
                        caseA, uploader, "OWNER_OVERSIGHT_ONLY", policyOnA))
                .isInstanceOf(DataIntegrityViolationException.class);

        // A valid same-case policy-scoped document persists.
        jdbc.update(insert, caseA, uploader, "ASSIGNED_INSURER_POLICY", policyOnA);
    }

    /** Patch E3 — document read/download authorization at the HTTP layer. */
    @Test
    void documentDownloadHonoursParticipantVisibility() throws Exception {
        String ioToken = accessToken(IO);
        long caseId = createCase(ioToken);
        long policyId = createPolicy(ioToken, caseId);

        mockMvc.perform(post("/api/v1/cases/" + caseId + "/participants")
                        .header("Authorization", "Bearer " + accessToken(CLERK))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":" + userId(INSURER)
                                + ",\"participantRole\":\"INSURER\",\"insurancePolicyId\":" + policyId + "}"))
                .andExpect(status().isCreated());

        byte[] pdf = "%PDF-1.4 test document".getBytes();
        MvcResult uploaded = mockMvc.perform(multipart("/api/v1/cases/" + caseId + "/documents")
                        .file(new MockMultipartFile("file", "record.pdf", "application/pdf", pdf))
                        .param("category", "MEDICAL_RECORD")
                        .param("title", "MRI report")
                        .header("Authorization", "Bearer " + ioToken))
                .andExpect(status().isOk())
                .andReturn();
        long documentId = objectMapper.readTree(uploaded.getResponse().getContentAsString())
                .get("documentId").asLong();

        String insurerToken = accessToken(INSURER);
        // Default OWNER_OVERSIGHT_ONLY: participant metadata and download are denied.
        mockMvc.perform(get("/api/v1/documents/" + documentId)
                        .header("Authorization", "Bearer " + insurerToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/documents/" + documentId + "/versions/1/download")
                        .header("Authorization", "Bearer " + insurerToken))
                .andExpect(status().isForbidden());

        // A participant cannot broaden visibility.
        mockMvc.perform(patch("/api/v1/documents/" + documentId + "/visibility")
                        .header("Authorization", "Bearer " + insurerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"visibility\":\"ASSIGNED_CASE_PARTICIPANTS\"}"))
                .andExpect(status().isForbidden());

        // The case owner classifies it policy-scoped for the assigned insurer.
        mockMvc.perform(patch("/api/v1/documents/" + documentId + "/visibility")
                        .header("Authorization", "Bearer " + ioToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"visibility\":\"ASSIGNED_INSURER_POLICY\",\"insurancePolicyId\":" + policyId + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.visibility").value("ASSIGNED_INSURER_POLICY"));

        mockMvc.perform(get("/api/v1/documents/" + documentId)
                        .header("Authorization", "Bearer " + insurerToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/documents/" + documentId + "/versions/1/download")
                        .header("Authorization", "Bearer " + insurerToken))
                .andExpect(status().isOk());
    }

    // --- helpers ------------------------------------------------------------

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

    private long verifiedPerson(long caseId, StakeholderRole role, String name) {
        Person person = personRepository.save(Person.record(caseId,
                PersonName.of(name + " " + UUID.randomUUID().toString().substring(0, 8)),
                null, null, null, null));
        person.verify(1L, Instant.now());
        Person saved = personRepository.save(person);
        stakeholderRepository.save(CaseStakeholder.of(caseId, saved.id(), role));
        return saved.id();
    }

    private long createCase(String token) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/cases")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firNumber\":\"PART/" + UUID.randomUUID().toString().substring(0, 8) + "\","
                                + "\"firDate\":\"2026-02-02\",\"policeStation\":\"PART Police Station\","
                                + "\"section\":\"279 IPC\",\"accidentDate\":\"2026-02-05\","
                                + "\"accidentPlace\":\"NH-48\",\"natureOfAccident\":\"INJURY\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private long createPolicy(String token, long caseId) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/cases/" + caseId + "/insurance")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"policyNumber\":\"POL/" + UUID.randomUUID().toString().substring(0, 8)
                                + "\",\"insurerName\":\"Example Insurance\"}"))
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
