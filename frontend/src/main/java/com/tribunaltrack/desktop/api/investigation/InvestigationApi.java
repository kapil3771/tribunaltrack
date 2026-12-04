package com.tribunaltrack.desktop.api.investigation;

import com.tribunaltrack.desktop.api.ApiClient;
import com.tribunaltrack.desktop.api.ApiException;
import com.tribunaltrack.desktop.api.investigation.dto.AccidentDetailRecord;
import com.tribunaltrack.desktop.api.investigation.dto.MechanicalInspectionRecord;
import com.tribunaltrack.desktop.api.investigation.dto.SitePlanRecord;
import com.tribunaltrack.desktop.api.investigation.dto.TreatmentRecordDto;
import com.tribunaltrack.desktop.api.investigation.dto.InvestigationRequests;
import com.tribunaltrack.desktop.api.investigation.dto.HospitalRecord;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * Typed bindings for existing case-scoped investigation reads and capture operations.
 */
public final class InvestigationApi {

    private static final String CASES = "/api/v1/cases";

    private final ApiClient client;

    public InvestigationApi(ApiClient client) {
        this.client = client;
    }

    /**
     * Accident details for a case. A {@code 404} means the investigation has not recorded
     * them yet (the backend throws when absent), which is surfaced as an empty result rather
     * than an error.
     */
    public Optional<AccidentDetailRecord> getAccidentDetails(long caseId, String accessToken) throws ApiException {
        try {
            AccidentDetailRecord record = client.getJson(
                    CASES + "/" + caseId + "/accident-details", AccidentDetailRecord.class, accessToken);
            return Optional.ofNullable(record);
        } catch (ApiException e) {
            if (e.statusCode() == 404) {
                return Optional.empty();
            }
            throw e;
        }
    }

    public List<MechanicalInspectionRecord> listMechanicalInspections(long caseId, String accessToken)
            throws ApiException {
        MechanicalInspectionRecord[] result = client.getJson(
                CASES + "/" + caseId + "/mechanical-inspections",
                MechanicalInspectionRecord[].class, accessToken);
        return result == null ? List.of() : List.copyOf(Arrays.asList(result));
    }

    /**
     * Site plan for a case. A {@code 404} means none has been recorded yet (the backend throws
     * when absent), surfaced as an empty result rather than an error.
     */
    public Optional<SitePlanRecord> getSitePlan(long caseId, String accessToken) throws ApiException {
        try {
            SitePlanRecord record = client.getJson(
                    CASES + "/" + caseId + "/site-plan", SitePlanRecord.class, accessToken);
            return Optional.ofNullable(record);
        } catch (ApiException e) {
            if (e.statusCode() == 404) {
                return Optional.empty();
            }
            throw e;
        }
    }

    public List<TreatmentRecordDto> listTreatments(long caseId, String accessToken) throws ApiException {
        TreatmentRecordDto[] result = client.getJson(
                CASES + "/" + caseId + "/treatments", TreatmentRecordDto[].class, accessToken);
        return result == null ? List.of() : List.copyOf(Arrays.asList(result));
    }

    public AccidentDetailRecord saveAccident(long caseId, InvestigationRequests.Accident request, String token)
            throws ApiException {
        return client.putJson(CASES + "/" + caseId + "/accident-details", request, AccidentDetailRecord.class, token);
    }
    public SitePlanRecord saveSitePlan(long caseId, InvestigationRequests.Scene request, String token)
            throws ApiException {
        return client.putJson(CASES + "/" + caseId + "/site-plan", request, SitePlanRecord.class, token);
    }
    public MechanicalInspectionRecord createInspection(long caseId, InvestigationRequests.Mechanical request, String token)
            throws ApiException {
        return client.postJson(CASES + "/" + caseId + "/mechanical-inspections", request, MechanicalInspectionRecord.class, token);
    }
    public TreatmentRecordDto createTreatment(long caseId, InvestigationRequests.Treatment request, String token)
            throws ApiException {
        return client.postJson(CASES + "/" + caseId + "/treatments", request, TreatmentRecordDto.class, token);
    }
    public List<HospitalRecord> listHospitals(String token) throws ApiException {
        HospitalRecord[] result = client.getJson("/api/v1/hospitals", HospitalRecord[].class, token);
        return result == null ? List.of() : List.copyOf(Arrays.asList(result));
    }
    public HospitalRecord createHospital(InvestigationRequests.HospitalDetails request, String token)
            throws ApiException {
        return client.postJson("/api/v1/hospitals", request, HospitalRecord.class, token);
    }
    public List<com.tribunaltrack.desktop.api.investigation.dto.VerificationRecord> listVerifications(long caseId, String token) throws ApiException {
        var result = client.getJson(CASES + "/" + caseId + "/verifications",
                com.tribunaltrack.desktop.api.investigation.dto.VerificationRecord[].class, token);
        return result == null ? List.of() : List.copyOf(Arrays.asList(result));
    }
    public com.tribunaltrack.desktop.api.investigation.dto.VerificationRecord createVerification(long caseId,
            InvestigationRequests.Verification request, String token) throws ApiException {
        return client.postJson(CASES + "/" + caseId + "/verifications", request,
                com.tribunaltrack.desktop.api.investigation.dto.VerificationRecord.class, token);
    }
}
