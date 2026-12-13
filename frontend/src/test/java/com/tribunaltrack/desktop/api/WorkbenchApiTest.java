package com.tribunaltrack.desktop.api;

import com.sun.net.httpserver.HttpServer;
import com.tribunaltrack.desktop.api.cases.CaseApi;
import com.tribunaltrack.desktop.api.workbench.WorkbenchApi;
import com.tribunaltrack.desktop.config.AppConfig;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.math.BigDecimal;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

class WorkbenchApiTest {
    private HttpServer server;
    private CaseApi cases;
    private volatile String path, method, authorization, response;
    private volatile int status = 200;
    @BeforeEach void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/api/v1", x -> {
            path=x.getRequestURI().toString();method=x.getRequestMethod();authorization=x.getRequestHeaders().getFirst("Authorization");
            byte[] bytes=response.getBytes(StandardCharsets.UTF_8);x.getResponseHeaders().set("Content-Type",status>=400?"application/problem+json":"application/json");
            x.sendResponseHeaders(status,bytes.length);try(var out=x.getResponseBody()){out.write(bytes);}
        });server.start();cases=new CaseApi(new ApiClient(new AppConfig("http://127.0.0.1:"+server.getAddress().getPort())));
    }
    @AfterEach void stop(){server.stop(0);}
    private void request(String expected){assertEquals("GET",method);assertEquals(expected,path);assertEquals("Bearer synthetic-token",authorization);}
    @Test void myWorkPreservesRecipientAndPolicySpecificDrilldowns() throws Exception {
        response="""
                {"username":"insurer","role":"INSURANCE_OFFICER","cases":[],"items":[
                  {"key":"1:XI","queue":"Policy responses","caseId":1,"caseReference":"R3/1","title":"Complete XI","state":"BLOCKED","reason":"Await review",
                   "dueDate":null,"link":{"caseId":1,"section":"FORMS","formNumber":"XI","policyId":15}},
                  {"key":"COPY:7","queue":"Received copies","caseId":2,"caseReference":"R3/2","title":"Read copy","state":"AVAILABLE","reason":"Addressed",
                   "link":{"caseId":2,"section":"RECEIVED_COPIES","resourceId":7}}],
                 "queues":[],"loadedAt":"2026-10-23T10:00:00Z","limitations":[]}
                """;
        var result=cases.workbench().mine("synthetic-token");request("/api/v1/work/me");
        assertEquals(15L,result.items().get(0).link().policyId());assertEquals(7L,result.items().get(1).link().resourceId());
        assertEquals("RECEIVED_COPIES",result.items().get(1).link().section());assertNotNull(result.loadedAt());
    }
    @Test void towerParsesSavedVersionAndDistinctFinanceAmounts() throws Exception {
        response="""
                {"caseRecord":{"id":1,"firNumber":"R3/1","status":"AWARDED"},"registeredBy":"io","accessSummary":"Registry oversight",
                 "activeStays":[],"actions":[],"sections":[],"timeline":[],"metrics":[],"loadedAt":"2026-10-23T10:00:00Z","limitations":[],
                 "awards":[{"award":{"id":4,"caseId":1,"computationId":6,"amount":"52000.00","interest":"125.00","status":"FINALIZED","draftRevision":2},
                   "computation":{"id":6,"caseId":1,"total":"52000.00","scenario":{"name":"Evidence","revision":2,"inputs":[]}},
                   "finance":{"principal":52000,"orderInterest":125,"payable":52125,"deposited":20000,"allocated":10000,"reportedPaid":7000,"evidencedPaid":6000,"protectedAmount":4000}}]}
                """;
        var result=cases.workbench().tower(1,"synthetic-token");request("/api/v1/cases/1/control-tower");
        var view=result.awards().get(0);assertEquals(6L,view.computation().id());assertEquals(2,view.computation().scenario().revision());
        assertEquals(new BigDecimal("125"),view.finance().orderInterest());assertEquals(new BigDecimal("7000"),view.finance().reportedPaid());
        assertEquals(new BigDecimal("6000"),view.finance().evidencedPaid());assertEquals(new BigDecimal("4000"),view.finance().protectedAmount());
    }
    @Test void protectedProjectionDenialRemainsAnExplicitApiError() {
        status=403;response="{\"title\":\"Forbidden\",\"status\":403,\"detail\":\"Current assignment revoked\"}";
        var error=assertThrows(ApiException.class,()->cases.workbench().tower(2,"synthetic-token"));
        assertEquals(403,error.statusCode());assertTrue(error.userMessage().contains("revoked"));
    }
    @Test void noticesUseExistingCaseReadResourceAndPreserveProof() throws Exception {
        response="[ {\"id\":17,\"caseId\":1,\"noticeType\":\"HEARING_NOTICE\",\"status\":\"SERVED\",\"servedDate\":\"2026-10-23\",\"proofReference\":\"Signed synthetic service\",\"acknowledgementReference\":\"Filed receipt\"} ]";
        var result=cases.proceedings().notices(1,"synthetic-token");request("/api/v1/cases/1/notices");
        assertEquals("Signed synthetic service",result.get(0).proofReference());assertEquals("Filed receipt",result.get(0).acknowledgementReference());
    }
    @Test void administrationReadsOnlySafeAccountProjection() throws Exception {
        response="[ {\"id\":9,\"username\":\"disabled.demo\",\"role\":\"OWNER\",\"enabled\":false,\"locked\":false} ]";
        var result=cases.administration().accounts("synthetic-token");request("/api/v1/users");assertFalse(result.get(0).enabled());
    }
    @Test void auditPaginationUsesTheExistingBoundedReadEndpoint() throws Exception {
        response="{\"content\":[],\"page\":2,\"size\":50,\"totalElements\":120,\"totalPages\":3}";
        var result=cases.administration().audit(2,"synthetic-token");request("/api/v1/audit?page=2&size=50");assertEquals(120,result.totalElements());
    }
}
