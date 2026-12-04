package com.tribunaltrack.desktop.api.cases;

import com.tribunaltrack.desktop.api.ApiClient;
import com.tribunaltrack.desktop.api.ApiException;
import com.tribunaltrack.desktop.api.cases.dto.CaseRecord;
import com.tribunaltrack.desktop.api.cases.dto.CreateParticipantRequest;
import com.tribunaltrack.desktop.api.cases.dto.CreateCaseRequest;
import com.tribunaltrack.desktop.api.cases.dto.CreateStakeholderRequest;
import com.tribunaltrack.desktop.api.cases.dto.ParticipantRecord;
import com.tribunaltrack.desktop.api.cases.dto.PersonRecord;
import com.tribunaltrack.desktop.api.cases.dto.StakeholderLink;
import com.tribunaltrack.desktop.api.cases.dto.VehicleRecord;
import com.tribunaltrack.desktop.api.cases.dto.AssignableAccount;
import com.tribunaltrack.desktop.api.cases.dto.InsurancePolicyRecord;
import com.tribunaltrack.desktop.api.cases.dto.VehicleDetails;
import com.tribunaltrack.desktop.api.cases.dto.PolicyDetails;

import java.util.Arrays;
import java.util.List;

/**
 * Typed bindings for case registration, parties, assignments, vehicles and policies.
 *
 * <p>The backend list endpoints return plain JSON arrays and support no server-side
 * filtering or pagination, so search/filter is applied client-side over the loaded list.
 */
public final class CaseApi {
    public com.tribunaltrack.desktop.api.compensation.CompensationApi compensation() { return new com.tribunaltrack.desktop.api.compensation.CompensationApi(client); }
    public com.tribunaltrack.desktop.api.workbench.WorkbenchApi workbench() {
        return new com.tribunaltrack.desktop.api.workbench.WorkbenchApi(client);
    }
    public com.tribunaltrack.desktop.api.admin.AdministrationApi administration() {
        return new com.tribunaltrack.desktop.api.admin.AdministrationApi(client);
    }

    private static final String CASES = "/api/v1/cases";

    private final ApiClient client;

    public CaseApi(ApiClient client) {
        this.client = client;
    }

    public List<CaseRecord> listCases(String accessToken) throws ApiException {
        return list(CASES, CaseRecord[].class, accessToken);
    }

    /**
     * Registers a new case ({@code POST /api/v1/cases}); requires the {@code CASE_CREATE}
     * authority. The backend returns {@code 201 Created} with the persisted case.
     */
    public CaseRecord createCase(CreateCaseRequest request, String accessToken) throws ApiException {
        return client.postJson(CASES, request, CaseRecord.class, accessToken);
    }

    public CaseRecord getCase(long id, String accessToken) throws ApiException {
        return client.getJson(CASES + "/" + id, CaseRecord.class, accessToken);
    }

    /** Persons registered within a case (identity + contact). */
    public List<PersonRecord> listPersons(long caseId, String accessToken) throws ApiException {
        return list(CASES + "/" + caseId + "/stakeholders/persons", PersonRecord[].class, accessToken);
    }

    /** Stakeholder role links (person id → role) for a case. */
    public List<StakeholderLink> listStakeholders(long caseId, String accessToken) throws ApiException {
        return list(CASES + "/" + caseId + "/stakeholders", StakeholderLink[].class, accessToken);
    }

    /**
     * Records a stakeholder against a case ({@code STAKEHOLDER_CREATE}). The record is
     * returned {@code UNVERIFIED}; verification is a separate registry action.
     */
    public PersonRecord createStakeholder(long caseId, CreateStakeholderRequest request,
                                          String accessToken) throws ApiException {
        return client.postJson(CASES + "/" + caseId + "/stakeholders", request,
                PersonRecord.class, accessToken);
    }

    /**
     * Explicitly verifies a pre-registered stakeholder record ({@code STAKEHOLDER_VERIFY}).
     * Until this succeeds the record cannot be assigned or used for account activation.
     */
    public PersonRecord verifyPerson(long caseId, long personId, String accessToken) throws ApiException {
        return client.postJson(CASES + "/" + caseId + "/stakeholders/persons/" + personId + "/verify",
                java.util.Map.of(), PersonRecord.class, accessToken);
    }

    /** Vehicles involved in a case. */
    public List<VehicleRecord> listVehicles(long caseId, String accessToken) throws ApiException {
        return list(CASES + "/" + caseId + "/vehicles", VehicleRecord[].class, accessToken);
    }

    /** Explicit case-participant assignments (insurer/SLSA/owner/claimant). */
    public List<ParticipantRecord> listParticipants(long caseId, String accessToken) throws ApiException {
        return list(CASES + "/" + caseId + "/participants", ParticipantRecord[].class, accessToken);
    }

    public List<AssignableAccount> listAssignableAccounts(long caseId, String accessToken) throws ApiException {
        return list(CASES + "/" + caseId + "/participants/assignable-accounts", AssignableAccount[].class, accessToken);
    }

    public List<InsurancePolicyRecord> listInsurancePolicies(long caseId, String accessToken) throws ApiException {
        return list(CASES + "/" + caseId + "/insurance", InsurancePolicyRecord[].class, accessToken);
    }

    public VehicleRecord saveVehicle(long caseId, Long vehicleId, VehicleDetails request, String token)
            throws ApiException {
        String path = CASES + "/" + caseId + "/vehicles";
        return vehicleId == null ? client.postJson(path, request, VehicleRecord.class, token)
                : client.putJson(path + "/" + vehicleId, request, VehicleRecord.class, token);
    }

    public InsurancePolicyRecord savePolicy(long caseId, Long policyId, PolicyDetails request, String token)
            throws ApiException {
        String path = CASES + "/" + caseId + "/insurance";
        return policyId == null ? client.postJson(path, request, InsurancePolicyRecord.class, token)
                : client.putJson(path + "/" + policyId, request, InsurancePolicyRecord.class, token);
    }

    public ParticipantRecord revokeParticipant(long caseId, long participantId, String token) throws ApiException {
        return client.deleteJson(CASES + "/" + caseId + "/participants/" + participantId,
                ParticipantRecord.class, token);
    }

    public PersonRecord correctStakeholder(long caseId, long personId,
            com.tribunaltrack.desktop.api.cases.dto.CorrectStakeholderRequest request, String token) throws ApiException {
        return client.postJson(CASES + "/" + caseId + "/stakeholders/persons/" + personId + "/corrections",
                request, PersonRecord.class, token);
    }

    public StakeholderLink addStakeholderRole(long caseId, long personId, String role, String token) throws ApiException {
        return client.postJson(CASES + "/" + caseId + "/stakeholders/persons/" + personId + "/roles",
                java.util.Map.of("role", role), StakeholderLink.class, token);
    }

    public com.tribunaltrack.desktop.api.documents.DocumentApi documents() {
        return new com.tribunaltrack.desktop.api.documents.DocumentApi(client);
    }

    public com.tribunaltrack.desktop.api.procedural.ProceedingsApi proceedings() {
        return new com.tribunaltrack.desktop.api.procedural.ProceedingsApi(client);
    }

    /**
     * Assigns a verified user account to a case as a participant ({@code PARTICIPANT_ASSIGN}).
     * The backend validates the user exists, is active, matches the participant role and that the
     * assignment is scoped to the selected case.
     */
    public ParticipantRecord assignParticipant(long caseId, CreateParticipantRequest request,
                                               String accessToken) throws ApiException {
        return client.postJson(CASES + "/" + caseId + "/participants", request,
                ParticipantRecord.class, accessToken);
    }

    private <T> List<T> list(String path, Class<T[]> type, String accessToken) throws ApiException {
        T[] result = client.getJson(path, type, accessToken);
        return result == null ? List.of() : List.copyOf(Arrays.asList(result));
    }
}
