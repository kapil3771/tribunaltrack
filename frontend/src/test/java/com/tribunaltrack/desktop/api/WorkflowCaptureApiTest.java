package com.tribunaltrack.desktop.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.sun.net.httpserver.HttpServer;
import com.tribunaltrack.desktop.api.cases.CaseApi;
import com.tribunaltrack.desktop.api.cases.dto.*;
import com.tribunaltrack.desktop.api.forms.FormApi;
import com.tribunaltrack.desktop.api.investigation.InvestigationApi;
import com.tribunaltrack.desktop.api.investigation.dto.InvestigationRequests;
import com.tribunaltrack.desktop.api.procedural.ProceedingsApi;
import com.tribunaltrack.desktop.api.workflow.WorkflowApi;
import com.tribunaltrack.desktop.config.AppConfig;
import com.tribunaltrack.desktop.ui.CaptureDialog;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Actual HTTP serialization of the desktop's typed capture contracts, including ISO dates and scoped identifiers. */
class WorkflowCaptureApiTest {
    private final JsonMapper json = JsonMapper.builder().build();
    private HttpServer server;
    private CaseApi cases;
    private InvestigationApi investigation;
    private FormApi forms;
    private volatile String method, path, authorization, response = "{\"id\":81}", body;
    private volatile int status = 200;

    @BeforeEach void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/v1", exchange -> {
            method = exchange.getRequestMethod(); path = exchange.getRequestURI().getPath();
            authorization = exchange.getRequestHeaders().getFirst("Authorization");
            body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", status >= 400 ? "application/problem+json" : "application/json");
            exchange.sendResponseHeaders(status, bytes.length);
            try (var out = exchange.getResponseBody()) { out.write(bytes); }
        });
        server.start();
        var client = new ApiClient(new AppConfig("http://127.0.0.1:" + server.getAddress().getPort()));
        cases = new CaseApi(client); investigation = new InvestigationApi(client); forms = new FormApi(client);
    }
    @AfterEach void stop() { server.stop(0); }
    private JsonNode sent(String expectedMethod, String expectedPath) throws Exception {
        assertEquals(expectedMethod, method); assertEquals(expectedPath, path); assertEquals("Bearer token", authorization);
        return body.isBlank() ? null : json.readTree(body);
    }

    @Test void vehicleAndPolicyCreateAndUpdateKeepSelectedCaseRelationships() throws Exception {
        var vehicle = new VehicleDetails("MH12AB1234", true, 31L, 31L);
        assertEquals(81L, cases.saveVehicle(5, null, vehicle, "token").id());
        assertEquals(31, sent("POST", "/api/v1/cases/5/vehicles").get("driverPersonId").asLong());
        cases.saveVehicle(5, 81L, vehicle, "token");
        assertTrue(sent("PUT", "/api/v1/cases/5/vehicles/81").get("offending").asBoolean());
        var policy = new PolicyDetails(81L, "POL-1", "2026 coverage", "Insurer", null);
        cases.savePolicy(5, null, policy, "token");
        assertEquals(81, sent("POST", "/api/v1/cases/5/insurance").get("vehicleId").asLong());
        cases.savePolicy(5, 99L, policy, "token");
        assertEquals("POL-1", sent("PUT", "/api/v1/cases/5/insurance/99").get("policyNumber").asText());
    }
    @Test void accidentAndSceneCaptureUsePutAndIsoDates() throws Exception {
        investigation.saveAccident(5, CaptureDialog.convert(Map.of("severity", "GRIEVOUS", "initialObservation", "Observed"),
                InvestigationRequests.Accident.class), "token");
        assertEquals("Observed", sent("PUT", "/api/v1/cases/5/accident-details").get("initialObservation").asText());
        investigation.saveSitePlan(5, CaptureDialog.convert(Map.of("preparationDate", LocalDate.of(2026,10,23), "numberOfLanes", 2),
                InvestigationRequests.Scene.class), "token");
        JsonNode payload = sent("PUT", "/api/v1/cases/5/site-plan");
        assertEquals("2026-10-23", payload.get("preparationDate").asText());
        assertEquals(2, payload.get("numberOfLanes").asInt());
    }
    @Test void investigationFindingsRemainSerializedJsonInsideTheTypedRequest() throws Exception {
        String findings = "{\"narrative\":\"X-ray confirms fracture\"}";
        investigation.createInspection(5, CaptureDialog.convert(Map.of("vehicleId", 81L,
                "inspectionDate", "2026-10-23", "findingsJson", findings), InvestigationRequests.Mechanical.class), "token");
        assertEquals(findings, sent("POST", "/api/v1/cases/5/mechanical-inspections").get("findingsJson").asText());
        investigation.createTreatment(5, CaptureDialog.convert(Map.of("personId", 33L, "hospitalId", 7L,
                "clinicalFindingsJson", findings, "patientAge", 34), InvestigationRequests.Treatment.class), "token");
        JsonNode payload = sent("POST", "/api/v1/cases/5/treatments");
        assertEquals(33, payload.get("personId").asLong()); assertEquals(7, payload.get("hospitalId").asLong());
        assertEquals("X-ray confirms fracture", json.readTree(payload.get("clinicalFindingsJson").asText()).get("narrative").asText());
    }
    @Test void verificationAndHospitalCaptureUseExistingEndpoints() throws Exception {
        investigation.createVerification(5, CaptureDialog.convert(Map.of("vehicleId", 81L, "licenceVerified", true,
                "licenceVerificationRemarks", "Original checked"), InvestigationRequests.Verification.class), "token");
        assertTrue(sent("POST", "/api/v1/cases/5/verifications").get("licenceVerified").asBoolean());
        investigation.createHospital(CaptureDialog.convert(Map.of("name", "Synthetic Hospital"), InvestigationRequests.HospitalDetails.class), "token");
        assertEquals("Synthetic Hospital", sent("POST", "/api/v1/hospitals").get("name").asText());
        response = "[{\"id\":7,\"name\":\"Synthetic Hospital\"}]";
        assertEquals(7L, investigation.listHospitals("token").get(0).id()); sent("GET", "/api/v1/hospitals");
    }
    @Test void partyCorrectionsKeepEvidenceAndRevocationUsesDeleteWithoutDeletingIdentity() throws Exception {
        cases.correctStakeholder(5, 31, new CorrectStakeholderRequest("Corrected", null, null, null, "Document discrepancy", 18L), "token");
        assertEquals(18, sent("POST", "/api/v1/cases/5/stakeholders/persons/31/corrections").get("evidenceDocumentId").asLong());
        cases.addStakeholderRole(5, 31, "DRIVER", "token");
        assertEquals("DRIVER", sent("POST", "/api/v1/cases/5/stakeholders/persons/31/roles").get("role").asText());
        cases.revokeParticipant(5, 66, "token"); sent("DELETE", "/api/v1/cases/5/participants/66");
    }
    @Test void contextAndImmutableContentDeserializeScopedChoicesAndVersion() throws Exception {
        response = """
                {"natureOfAccident":"INJURY","caseFields":{"caseStatus":"IAR_FILED"},
                 "claimants":[{"id":33,"label":"Assigned claimant"}],"vehicles":[],"policies":[],
                 "documents":[{"id":18,"label":"Signed source"}],"submittedForms":["I","V"]}
                """;
        var context = forms.captureContext(5, "token"); sent("GET", "/api/v1/cases/5/forms/capture-context");
        assertEquals("IAR_FILED", context.caseFields().get("caseStatus")); assertEquals(33L, context.claimants().get(0).id());
        response = "{\"captureVersion\":\"injury-v1\",\"evidenceVersionNumber\":1,\"recordedOn\":\"2026-10-23\"}";
        var content = forms.content(81, "token"); sent("GET", "/api/v1/forms/81/content");
        assertEquals(1, content.get("evidenceVersionNumber")); assertEquals("2026-10-23", content.get("recordedOn"));
    }
    @Test void evidencedMilestoneUsesExistingEndpointAndPropagatesPermissionFailure() throws Exception {
        var client = new ApiClient(new AppConfig("http://127.0.0.1:" + server.getAddress().getPort()));
        var workflow = new WorkflowApi(client);
        response = "{\"id\":81,\"milestone\":\"SECTION_173_REPORT\"}";
        workflow.recordMilestone(5, "SECTION_173_REPORT", "Recorded submission | Document #18, version 2", "token");
        JsonNode payload = sent("POST", "/api/v1/cases/5/workflow/milestones");
        assertEquals("SECTION_173_REPORT", payload.get("milestone").asText());
        assertTrue(payload.get("detail").asText().contains("Document #18, version 2"));
        status = 403; response = "{\"status\":403,\"detail\":\"Deadline administration permission required\"}";
        ApiException denied = assertThrows(ApiException.class,
                () -> workflow.recordMilestone(5, "SECTION_173_REPORT", "Recorded submission", "token"));
        assertEquals(403, denied.statusCode());
    }
    @Test void proceedingsKeepActualDatesReasonsAndCertifiedDocumentRelationship() throws Exception {
        var api = cases.proceedings(); LocalDate date = LocalDate.of(2026,10,23);
        api.schedule(5, new ProceedingsApi.Schedule("SCRUTINY", date, "10:30", "Tribunal"), "token");
        assertEquals("2026-10-23", sent("POST", "/api/v1/cases/5/hearings").get("scheduledDate").asText());
        api.held(81, new ProceedingsApi.Held(date, "DAR reviewed"), "token");
        assertEquals("DAR reviewed", sent("PATCH", "/api/v1/hearings/81/held").get("outcomeNotes").asText());
        api.adjourn(82, new ProceedingsApi.Adjourn("Witness unavailable", date.plusDays(1)), "token");
        assertEquals("2026-10-24", sent("PATCH", "/api/v1/hearings/82/adjourn").get("nextHearingDate").asText());
        api.draft(5, new ProceedingsApi.Draft(81L, "DIRECTIONS", null, "Review directions", date, "Reasoned directions"), "token");
        assertEquals(81, sent("POST", "/api/v1/cases/5/orders").get("hearingId").asLong());
        api.pronounce(91, new ProceedingsApi.Pronounce(date, "Tribunal"), "token");
        assertEquals("Tribunal", sent("PATCH", "/api/v1/orders/91/pronounce").get("pronouncedBy").asText());
        api.certify(91, 18, "token");
        assertEquals(18, sent("PATCH", "/api/v1/orders/91/certified-copy").get("documentId").asLong());
    }
    @Test void protectedVisibilityRetainsExplicitPolicyScopeAndServerErrors() throws Exception {
        cases.documents().changeVisibility(18, "ASSIGNED_INSURER", 99L, "token");
        JsonNode payload = sent("PATCH", "/api/v1/documents/18/visibility");
        assertEquals(99, payload.get("insurancePolicyId").asLong());
        status = 403; response = "{\"status\":403,\"title\":\"Forbidden\",\"detail\":\"Policy is outside your assignment\"}";
        ApiException error = assertThrows(ApiException.class,
                () -> cases.savePolicy(5, 99L, new PolicyDetails(null,"POL","Period","Insurer",null), "token"));
        assertEquals(403, error.statusCode()); assertTrue(error.userMessage().contains("outside your assignment"));
    }
}
