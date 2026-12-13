package com.tribunaltrack.desktop.api.investigation;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import com.tribunaltrack.desktop.api.ApiClient;
import com.tribunaltrack.desktop.api.investigation.dto.AccidentDetailRecord;
import com.tribunaltrack.desktop.api.investigation.dto.MechanicalInspectionRecord;
import com.tribunaltrack.desktop.api.investigation.dto.SitePlanRecord;
import com.tribunaltrack.desktop.api.investigation.dto.TreatmentRecordDto;
import com.tribunaltrack.desktop.config.AppConfig;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InvestigationApiTest {

    // Null fields are omitted by the backend (Jackson non_null), so this fixture mirrors that.
    private static final String ACCIDENT_JSON =
            "{\"id\":5,\"caseId\":1,\"severity\":\"GRIEVOUS\",\"collisionType\":\"HEAD_ON\"," +
            "\"collisionNature\":\"SINGLE\",\"initialObservation\":\"Rear-ended at the junction\"," +
            "\"weatherCondition\":\"RAIN\",\"lightCondition\":\"DARK\",\"accidentSpot\":\"NH-44 Km 12\"," +
            "\"visibility\":\"POOR\",\"roadClassification\":\"NATIONAL_HIGHWAY\",\"localBody\":\"Demo Nagar\"}";

    private static final String INSPECTIONS_JSON = "[" +
            "{\"id\":1,\"caseId\":1,\"vehicleId\":1,\"inspectionDate\":\"2026-02-10\"," +
            "\"inspectorName\":\"M. Technician\",\"inspectorRegistrationNo\":\"INS-9\"," +
            "\"signatureDate\":\"2026-02-11\",\"inspectionLocation\":\"Central Workshop\"," +
            "\"paintTransferFound\":true,\"paintTransferColour\":\"BLUE\"," +
            "\"paintTransferLocation\":\"front bumper\",\"scratchType\":\"LINEAR\"," +
            "\"scratchLocation\":\"left door\",\"pointOfImpact\":\"FRONT\"," +
            "\"steeringCondition\":\"OK\",\"wheelsCondition\":\"DAMAGED\"," +
            "\"damageDescription\":\"Bumper dented\",\"findingsJson\":\"clean\"}," +
            "{\"id\":2,\"caseId\":1,\"vehicleId\":1,\"inspectionDate\":\"2026-03-01\"," +
            "\"inspectorName\":\"R. Inspector\",\"paintTransferFound\":false}]";

    private static final String PROBLEM_JSON =
            "{\"title\":\"Resource Not Found\",\"status\":404,\"detail\":\"AccidentDetail 2 not found\"," +
            "\"instance\":\"/api/v1/cases/2/accident-details\"}";

    private static final String SITE_PLAN_JSON =
            "{\"id\":9,\"caseId\":1,\"preparationDate\":\"2026-02-06\",\"collisionFromType\":\"FRONT\"," +
            "\"roadDirection\":\"NORTH_SOUTH\",\"numberOfLanes\":4,\"roadWidth\":\"14 m\",\"areaType\":\"URBAN\"," +
            "\"roadOwningAgency\":\"NHAI\",\"structureType\":\"PLAIN\",\"roadSurfaceType\":\"BITUMINOUS\"," +
            "\"surfaceCondition\":\"DRY\",\"carriagewayType\":\"DIVIDED\",\"accidentLocation\":\"NH-48 Km 22\"," +
            "\"horizontalCurve\":\"STRAIGHT\",\"verticalCurve\":\"LEVEL\",\"junctionType\":\"CROSS\"," +
            "\"junctionControl\":\"UNCONTROLLED\",\"sightDistance\":\"ADEQUATE\",\"speedLimit\":\"60\"," +
            "\"roadMargins\":\"CLEAR\",\"terrainType\":\"PLAIN\",\"surfaceGradientType\":\"LEVEL\"," +
            "\"physicalDividerBarrier\":true,\"medianType\":\"RAISED\",\"pedestrianInfrastructure\":\"NONE\"," +
            "\"ongoingRoadWork\":false,\"roadMarkings\":\"PRESENT\",\"roadSignBoard\":\"PRESENT\"," +
            "\"roadAccidentFactors\":\"SPEEDING\",\"detailedSitePlan\":\"Sketch attached\"}";

    private static final String TREATMENTS_JSON = "[" +
            "{\"id\":1,\"caseId\":1,\"personId\":1,\"hospitalId\":1,\"patientType\":\"INJURED\"," +
            "\"patientName\":\"Patient One\",\"patientAge\":34,\"gender\":\"MALE\"," +
            "\"accidentRegisterNumber\":\"AR-100\",\"injurySeverity\":\"GRIEVOUS\"," +
            "\"treatmentDate\":\"2026-02-06\",\"clinicalFindingsJson\":\"fracture\"," +
            "\"injuryHistory\":\"none\",\"injuryDetails\":\"left leg\",\"doctorName\":\"Dr A\"," +
            "\"doctorRegistrationNo\":\"REG-1\",\"conditionAtAdmission\":\"STABLE\"," +
            "\"treatmentGiven\":\"surgery\",\"conditionAtDischarge\":\"IMPROVED\"," +
            "\"dischargeAdvice\":\"rest\",\"remarks\":\"follow-up\"}," +
            "{\"id\":2,\"caseId\":1,\"personId\":1,\"patientType\":\"OUTPATIENT\"," +
            "\"patientName\":\"Patient One\",\"injurySeverity\":\"SIMPLE\"}]";

    private HttpServer server;
    private InvestigationApi api;

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/v1/cases", this::handle);
        server.start();
        AppConfig config = new AppConfig("http://127.0.0.1:" + server.getAddress().getPort());
        api = new InvestigationApi(new ApiClient(config));
    }

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop(0);
        }
    }

    private void handle(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        switch (path) {
            case "/api/v1/cases/1/accident-details" -> respond(exchange, 200, ACCIDENT_JSON);
            case "/api/v1/cases/2/accident-details" -> respond(exchange, 404, PROBLEM_JSON);
            case "/api/v1/cases/1/mechanical-inspections" -> respond(exchange, 200, INSPECTIONS_JSON);
            case "/api/v1/cases/3/mechanical-inspections" -> respond(exchange, 200, "[]");
            case "/api/v1/cases/1/site-plan" -> respond(exchange, 200, SITE_PLAN_JSON);
            case "/api/v1/cases/2/site-plan" -> respond(exchange, 404, PROBLEM_JSON);
            case "/api/v1/cases/1/treatments" -> respond(exchange, 200, TREATMENTS_JSON);
            case "/api/v1/cases/3/treatments" -> respond(exchange, 200, "[]");
            default -> respond(exchange, 404, PROBLEM_JSON);
        }
    }

    private static void respond(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    @Test
    void accidentDetailsParsesAvailableFieldsAndOmitsMissing() throws Exception {
        Optional<AccidentDetailRecord> result = api.getAccidentDetails(1L, "token");

        assertTrue(result.isPresent());
        AccidentDetailRecord record = result.get();
        assertEquals(5L, record.id());
        assertEquals("GRIEVOUS", record.severity());
        assertEquals("HEAD_ON", record.collisionType());
        assertEquals("NH-44 Km 12", record.accidentSpot());
        assertEquals("NATIONAL_HIGHWAY", record.roadClassification());
        assertNull(record.loadCondition1());
    }

    @Test
    void accidentDetailsAbsentIsEmptyNotError() throws Exception {
        assertTrue(api.getAccidentDetails(2L, "token").isEmpty());
    }

    @Test
    void mechanicalInspectionsParsesCollectionWithEveryField() throws Exception {
        List<MechanicalInspectionRecord> records = api.listMechanicalInspections(1L, "token");

        assertEquals(2, records.size());
        MechanicalInspectionRecord first = records.get(0);
        assertEquals(1L, first.id());
        assertEquals(1L, first.vehicleId());
        assertEquals(LocalDate.of(2026, 2, 10), first.inspectionDate());
        assertEquals(LocalDate.of(2026, 2, 11), first.signatureDate());
        assertEquals("M. Technician", first.inspectorName());
        assertEquals("INS-9", first.inspectorRegistrationNo());
        assertEquals("Central Workshop", first.inspectionLocation());
        assertTrue(first.paintTransferFound());
        assertEquals("BLUE", first.paintTransferColour());
        assertEquals("front bumper", first.paintTransferLocation());
        assertEquals("LINEAR", first.scratchType());
        assertEquals("left door", first.scratchLocation());
        assertEquals("FRONT", first.pointOfImpact());
        assertEquals("OK", first.steeringCondition());
        assertEquals("DAMAGED", first.wheelsCondition());
        assertEquals("Bumper dented", first.damageDescription());
        assertEquals("clean", first.findingsJson());

        assertFalse(records.get(1).paintTransferFound());
        assertNull(records.get(1).paintTransferLocation());
    }

    @Test
    void mechanicalInspectionsEmptyListIsEmpty() throws Exception {
        assertTrue(api.listMechanicalInspections(3L, "token").isEmpty());
    }

    @Test
    void sitePlanParsesAvailableFieldsAndOmitsMissing() throws Exception {
        Optional<SitePlanRecord> result = api.getSitePlan(1L, "token");

        assertTrue(result.isPresent());
        SitePlanRecord plan = result.get();
        assertEquals(9L, plan.id());
        assertEquals(LocalDate.of(2026, 2, 6), plan.preparationDate());
        assertEquals("NHAI", plan.roadOwningAgency());
        assertEquals(4, plan.numberOfLanes());
        assertTrue(plan.physicalDividerBarrier());
        assertFalse(plan.ongoingRoadWork());
        assertEquals("Sketch attached", plan.detailedSitePlan());
    }

    @Test
    void sitePlanAbsentIsEmptyNotError() throws Exception {
        assertTrue(api.getSitePlan(2L, "token").isEmpty());
    }

    @Test
    void treatmentsParsesCollectionWithEveryField() throws Exception {
        List<TreatmentRecordDto> records = api.listTreatments(1L, "token");

        assertEquals(2, records.size());
        TreatmentRecordDto first = records.get(0);
        assertEquals(1L, first.id());
        assertEquals(1L, first.personId());
        assertEquals(1L, first.hospitalId());
        assertEquals("INJURED", first.patientType());
        assertEquals("Patient One", first.patientName());
        assertEquals(34, first.patientAge());
        assertEquals("MALE", first.gender());
        assertEquals("AR-100", first.accidentRegisterNumber());
        assertEquals("GRIEVOUS", first.injurySeverity());
        assertEquals(LocalDate.of(2026, 2, 6), first.treatmentDate());
        assertEquals("fracture", first.clinicalFindingsJson());
        assertEquals("Dr A", first.doctorName());
        assertEquals("REG-1", first.doctorRegistrationNo());
        assertEquals("surgery", first.treatmentGiven());
        assertEquals("IMPROVED", first.conditionAtDischarge());
        assertEquals("follow-up", first.remarks());

        assertNull(records.get(1).treatmentDate());
        assertNull(records.get(1).hospitalId());
    }

    @Test
    void treatmentsEmptyListIsEmpty() throws Exception {
        assertTrue(api.listTreatments(3L, "token").isEmpty());
    }
}
