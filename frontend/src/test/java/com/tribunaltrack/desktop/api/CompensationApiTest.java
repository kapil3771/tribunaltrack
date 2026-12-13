package com.tribunaltrack.desktop.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.sun.net.httpserver.HttpServer;
import com.tribunaltrack.desktop.api.compensation.CompensationApi;
import com.tribunaltrack.desktop.api.compensation.CompensationApi.*;
import com.tribunaltrack.desktop.config.AppConfig;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

class CompensationApiTest {
    private final JsonMapper json=JsonMapper.builder().build();
    private HttpServer server;
    private CompensationApi api;
    private volatile String method,path,body,response="{}",authorization;
    private volatile int status=200;
    @BeforeEach void start() throws Exception {
        server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/api/v1",e->{method=e.getRequestMethod();path=e.getRequestURI().toString();authorization=e.getRequestHeaders().getFirst("Authorization");
            body=new String(e.getRequestBody().readAllBytes(),StandardCharsets.UTF_8);var bytes=response.getBytes(StandardCharsets.UTF_8);
            e.getResponseHeaders().set("Content-Type",status>=400?"application/problem+json":"application/json");
            e.sendResponseHeaders(status,bytes.length);try(var out=e.getResponseBody()){out.write(bytes);}});
        server.start();api=new CompensationApi(new ApiClient(new AppConfig("http://127.0.0.1:"+server.getAddress().getPort())));
    }
    @AfterEach void stop(){server.stop(0);}
    private JsonNode sent(String verb,String uri)throws Exception{assertEquals(verb,method);assertEquals(uri,path);assertEquals("Bearer token",authorization);return json.readTree(body);}
    @Test void scenarioSaveSendsOnlyInputsAndPriorRevisionRatherThanClientTotals() throws Exception {
        response="{\"id\":44,\"total\":120.25,\"items\":{\"TREATMENT_EXPENSES\":120.25},\"scenario\":{\"name\":\"Evidence\",\"revision\":2,\"inputs\":[]}}";
        var result=api.saveScenario(5,new SaveScenario("Evidence",33L,42L,"Entered heads",List.of(
                new InputRequest("TREATMENT_EXPENSES",new BigDecimal("120.25"),"EVIDENCE_LINKED","Uploaded bill",18L,2))),"token");
        var sent=sent("POST","/api/v1/cases/5/compensation/scenarios");assertEquals(42,sent.get("previousComputationId").asLong());
        assertFalse(sent.has("total"));assertEquals(2,sent.get("inputs").get(0).get("versionNumber").asInt());
        assertEquals(new BigDecimal("120.25"),result.total());assertEquals(2,result.scenario().revision());
    }
    @Test void reviewAndFinalizationCarryRecordedDecisionRevisionAndExactInterest() throws Exception {
        api.review(7,new ReviewRequest(2,"APPROVE","Reviewed","Assumptions accepted",new BigDecimal("10.25"),"Order passage",18L,3),"token");
        var sent=sent("POST","/api/v1/awards/7/reviews");assertEquals("10.25",sent.get("interestAmount").asText());assertEquals(3,sent.get("orderVersionNumber").asInt());
        api.finalizeAward(7,new Finalize(LocalDate.of(2026,10,24),new BigDecimal("10.25"),2,9L),"token");
        sent=sent("PATCH","/api/v1/awards/7/finalize");assertEquals(9,sent.get("reviewId").asLong());assertEquals(2,sent.get("expectedDraftRevision").asInt());assertEquals("2026-10-24",sent.get("awardDate").asText());
    }
    @Test void paymentSendsPinnedUploadedEvidenceAndActualAmount() throws Exception {
        api.payment(7,new PaymentRequest(33L,"Injured claimant",new BigDecimal("70.25"),LocalDate.of(2026,10,24),"Payer","NEFT","UTR",18L,2),"token");
        var sent=sent("POST","/api/v1/awards/7/payments");assertEquals(33,sent.get("recipientPersonId").asLong());assertEquals(18,sent.get("evidenceDocumentId").asLong());assertEquals(2,sent.get("evidenceVersionNumber").asInt());
    }
    @Test void financeKeepsPrincipalInterestDepositsAllocationsAndEvidenceDistinct() throws Exception {
        response="""
                {"principal":100,"orderInterest":10,"payable":110,"deposited":110,"allocated":110,"released":70,
                 "protectedAmount":40,"reportedPaid":70,"evidencedPaid":30,"remainingRelease":40,"depositStatus":"COMPLETE",
                 "payments":[{"id":8,"amount":30,"status":"PARTIAL","evidence":{"documentId":18,"versionNumber":2,"contentHash":"abc"}}],
                 "allocations":[],"depositEntries":[],"obligations":[],"blockers":["Missing payment evidence"]}
                """;
        var finance=api.finance(7,"token");assertEquals("/api/v1/awards/7/finance",path);
        assertEquals(new BigDecimal("10"),finance.orderInterest());assertEquals(new BigDecimal("30"),finance.evidencedPaid());assertEquals(2,finance.payments().get(0).evidence().versionNumber());
        assertEquals(List.of("Missing payment evidence"),finance.blockers());
    }
    @Test void authorizationAndStaleRevisionErrorsRemainVisible() {
        status=403;response="{\"status\":403,\"detail\":\"Current account cannot finalize\"}";
        assertEquals(403,assertThrows(ApiException.class,()->api.finalizeAward(7,new Finalize(LocalDate.now(),BigDecimal.ZERO,2,9L),"token")).statusCode());
        status=400;response="{\"status\":400,\"detail\":\"Draft changed; reload before continuing\"}";
        assertTrue(assertThrows(ApiException.class,()->api.revise(7,new Revise(1,44L,"CONSENT","Reasons"),"token")).userMessage().contains("reload"));
    }
    @Test void completeReportsAndImmutableSummaryUseSavedIds() throws Exception {
        response="पुरावा — complete saved revision";
        var report=api.computationReport(44,"html","token");assertEquals("/api/v1/compensation/44/report?format=html",path);
        assertEquals(response,new String(report.content(),StandardCharsets.UTF_8));
        response="{}";api.summary(7,"XVI","token");sent("POST","/api/v1/awards/7/summaries/XVI");
    }
}
