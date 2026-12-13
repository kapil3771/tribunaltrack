package com.tribunaltrack.desktop.api.cases;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import com.tribunaltrack.desktop.api.ApiClient;
import com.tribunaltrack.desktop.api.ApiException;
import com.tribunaltrack.desktop.api.cases.dto.CaseRecord;
import com.tribunaltrack.desktop.api.cases.dto.PersonRecord;
import com.tribunaltrack.desktop.api.cases.dto.StakeholderLink;
import com.tribunaltrack.desktop.api.cases.dto.VehicleRecord;
import com.tribunaltrack.desktop.config.AppConfig;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CaseApiTest {

    private static final String LIST_JSON = "[" +
            "{\"id\":1,\"firNumber\":\"FIR/2026/0001\",\"firDate\":\"2026-01-05\"," +
            "\"policeStation\":\"Civil Lines\",\"section\":\"166 MV Act\",\"accidentDate\":\"2026-01-03\"," +
            "\"accidentTime\":\"09:30:00\",\"accidentPlace\":\"NH-44 near Km 12\"," +
            "\"natureOfAccident\":\"HEAD_ON\",\"status\":\"REGISTERED\"}," +
            "{\"id\":2,\"firNumber\":\"FIR/2026/0002\",\"firDate\":\"2026-02-11\"," +
            "\"policeStation\":\"Kotwali\",\"section\":\"134A MV Act\",\"accidentDate\":\"2026-02-09\"," +
            "\"accidentTime\":\"18:45:00\",\"accidentPlace\":\"Ring Road Junction\"," +
            "\"natureOfAccident\":\"REAR_END\",\"status\":\"AWARDED\"}]";

    private static final String SINGLE_JSON =
            "{\"id\":7,\"firNumber\":\"FIR/2026/0007\",\"firDate\":\"2026-03-01\"," +
            "\"policeStation\":\"Sadar\",\"section\":\"166 MV Act\",\"accidentDate\":\"2026-02-27\"," +
            "\"accidentTime\":\"07:15:00\",\"accidentPlace\":\"Bypass Road\"," +
            "\"natureOfAccident\":\"SIDE_SWIPE\",\"status\":\"DRAFT\"}";

    private static final String PERSONS_JSON = "[" +
            "{\"id\":1,\"caseId\":10,\"name\":\"Asha Verma\",\"address\":\"12 MG Road\"," +
            "\"mobile\":\"9800000001\",\"email\":\"asha@example.test\"," +
            "\"aadhaarMasked\":\"XXXX-XXXX-1234\",\"pan\":\"ABCDE1234F\"}," +
            "{\"id\":2,\"caseId\":10,\"name\":\"Bala Rao\",\"address\":null,\"mobile\":null," +
            "\"email\":null,\"aadhaarMasked\":null,\"pan\":null}]";

    private static final String STAKEHOLDERS_JSON = "[" +
            "{\"caseId\":10,\"personId\":1,\"role\":\"VICTIM\"}," +
            "{\"caseId\":10,\"personId\":2,\"role\":\"OWNER\"}," +
            "{\"caseId\":10,\"personId\":2,\"role\":\"DRIVER\"}]";

    private static final String VEHICLES_JSON = "[" +
            "{\"id\":1,\"caseId\":10,\"registrationNumber\":\"KA01AB1234\"," +
            "\"offending\":true,\"driverPersonId\":2,\"ownerPersonId\":2}," +
            "{\"id\":2,\"caseId\":10,\"registrationNumber\":null," +
            "\"offending\":false,\"driverPersonId\":null,\"ownerPersonId\":null}]";

    private static final String PROBLEM_JSON =
            "{\"title\":\"Not Found\",\"status\":404,\"detail\":\"Case not found\",\"instance\":\"/api/v1/cases/404\"}";

    private HttpServer server;
    private CaseApi caseApi;
    private final AtomicReference<String> authorizationHeader = new AtomicReference<>();

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/v1/cases", this::handle);
        server.start();

        AppConfig config = new AppConfig("http://127.0.0.1:" + server.getAddress().getPort());
        caseApi = new CaseApi(new ApiClient(config));
    }

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop(0);
        }
    }

    private void handle(HttpExchange exchange) throws IOException {
        authorizationHeader.set(exchange.getRequestHeaders().getFirst("Authorization"));
        String path = exchange.getRequestURI().getPath();
        switch (path) {
            case "/api/v1/cases" -> respond(exchange, 200, LIST_JSON);
            case "/api/v1/cases/7" -> respond(exchange, 200, SINGLE_JSON);
            case "/api/v1/cases/10/stakeholders/persons" -> respond(exchange, 200, PERSONS_JSON);
            case "/api/v1/cases/10/stakeholders" -> respond(exchange, 200, STAKEHOLDERS_JSON);
            case "/api/v1/cases/10/vehicles" -> respond(exchange, 200, VEHICLES_JSON);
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
    void listCasesParsesArrayAndForwardsBearerToken() throws Exception {
        List<CaseRecord> cases = caseApi.listCases("test-token");

        assertEquals(2, cases.size());
        assertEquals("FIR/2026/0001", cases.get(0).firNumber());
        assertEquals("Civil Lines", cases.get(0).policeStation());
        assertEquals(LocalDate.of(2026, 1, 3), cases.get(0).accidentDate());
        assertEquals("AWARDED", cases.get(1).status());
        assertEquals("Bearer test-token", authorizationHeader.get());
    }

    @Test
    void getCaseParsesSingleRecordIncludingTime() throws Exception {
        CaseRecord record = caseApi.getCase(7L, "test-token");

        assertEquals(7L, record.id());
        assertEquals("Sadar", record.policeStation());
        assertEquals(LocalTime.of(7, 15), record.accidentTime());
        assertEquals("DRAFT", record.status());
    }

    @Test
    void listPersonsParsesIdentityAndContactFields() throws Exception {
        List<PersonRecord> persons = caseApi.listPersons(10L, "test-token");

        assertEquals(2, persons.size());
        assertEquals("Asha Verma", persons.get(0).name());
        assertEquals("9800000001", persons.get(0).mobile());
        assertEquals("XXXX-XXXX-1234", persons.get(0).aadhaarMasked());
        assertEquals("ABCDE1234F", persons.get(0).pan());
        assertNull(persons.get(1).mobile());
    }

    @Test
    void listStakeholdersParsesRoleLinks() throws Exception {
        List<StakeholderLink> links = caseApi.listStakeholders(10L, "test-token");

        assertEquals(3, links.size());
        assertEquals(1L, links.get(0).personId());
        assertEquals("VICTIM", links.get(0).role());
        assertEquals("DRIVER", links.get(2).role());
    }

    @Test
    void listVehiclesParsesOffendingFlagAndPersonRefs() throws Exception {
        List<VehicleRecord> vehicles = caseApi.listVehicles(10L, "test-token");

        assertEquals(2, vehicles.size());
        assertEquals("KA01AB1234", vehicles.get(0).registrationNumber());
        assertTrue(vehicles.get(0).offending());
        assertEquals(2L, vehicles.get(0).driverPersonId());
        assertNull(vehicles.get(1).registrationNumber());
        assertFalse(vehicles.get(1).offending());
        assertNull(vehicles.get(1).ownerPersonId());
    }

    @Test
    void nonSuccessStatusMapsToApiExceptionWithProblem() {
        ApiException error = assertThrows(ApiException.class, () -> caseApi.getCase(404L, "test-token"));

        assertEquals(404, error.statusCode());
        assertEquals("Case not found", error.userMessage());
    }
}
