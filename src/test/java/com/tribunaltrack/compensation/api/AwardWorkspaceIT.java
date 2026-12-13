package com.tribunaltrack.compensation.api;

import com.tribunaltrack.identity.app.UserAdminService;
import com.tribunaltrack.identity.domain.model.User;
import com.tribunaltrack.support.PostgresIntegrationTest;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.*;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.*;
import tools.jackson.databind.*;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

/** Real desktop contracts on a prepared synthetic adult injury case; the full preceding journey is covered by MactWorkflowE2EIT. */
@SpringBootTest @AutoConfigureMockMvc @Testcontainers
class AwardWorkspaceIT {
    @Container private static final PostgreSQLContainer<?> POSTGRES=new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("tribunaltrack_run2_awards_only").withUsername("run2_awards").withPassword("synthetic-only").withReuse(false);
    @DynamicPropertySource static void properties(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url",POSTGRES::getJdbcUrl);r.add("spring.datasource.username",POSTGRES::getUsername);r.add("spring.datasource.password",POSTGRES::getPassword);
        r.add("security.jwt.private-key-location",()->"classpath:keys/test-private.pem");r.add("security.jwt.public-key-location",()->"classpath:keys/test-public.pem");
        r.add("security.pii.encryption-key",()->PostgresIntegrationTest.TEST_PII_ENCRYPTION_KEY);r.add("security.identity.rate-limit.enabled",()->"false");
        r.add("app.bootstrap.initial-user.enabled",()->"false");r.add("app.documents.storage.type",()->"memory");
    }
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired JdbcTemplate jdbc;
    @Autowired UserAdminService accounts;
    @Autowired com.tribunaltrack.compensation.domain.repository.CompensationComputationRepository computations;
    @Autowired org.springframework.transaction.PlatformTransactionManager transactions;
    private static final String PASSWORD="Run2-synthetic-password-1";
    private User clerkAccount;
    private String io,otherIo,clerk,admin;
    private long caseId,claimant,source;

    @BeforeEach void fixture() throws Exception {
        assertThat(jdbc.queryForObject("select current_database()",String.class)).isEqualTo("tribunaltrack_run2_awards_only");
        assertThat(POSTGRES.getMappedPort(5432)).isNotIn(5432,55432);
        io=token(account("IO"));otherIo=token(account("IO"));clerkAccount=account("TRIBUNAL_CLERK");clerk=token(clerkAccount);admin=token(account("ADMIN"));
        caseId=send("POST","/api/v1/cases",io,Map.of("firNumber","RUN2-"+UUID.randomUUID(),"firDate","2026-10-23",
                "policeStation","Synthetic Station","accidentDate","2026-10-23","natureOfAccident","INJURY"),201).get("id").asLong();
        claimant=send("POST",path("/stakeholders"),io,Map.of("role","CLAIMANT","name","Synthetic injured adult — पुरावा"),201).get("id").asLong();
        send("POST",path("/stakeholders/persons/"+claimant+"/verify"),clerk,Map.of(),200);
        source=document("MEDICAL_RECORD","Synthetic medical source");
        // Prepared insurer-decision fixture: never production data and not claimed as GUI/form completion.
        for(String form:List.of("I","II","III","IV","V","VI","VII","XI"))jdbc.update("""
                insert into form_submissions(case_id,form_number,payload_json,submitted_by,submitted_at,status)
                values(?,?,'{"fixture":"Run2 prepared injury"}'::jsonb,?,now(),'SUBMITTED')
                """,caseId,form,clerkAccount.id());
        jdbc.update("update cases set current_status='INSURER_DECISION' where id=?",caseId);
        send("POST",path("/workflow/milestones"),clerk,Map.of("milestone","CLAIMANT_RESPONSE","detail","Synthetic received response"),200);
    }
    private User account(String role) {String name="r2"+role.toLowerCase(Locale.ROOT)+UUID.randomUUID().toString().replace("-","").substring(0,10);
        return accounts.provision(name,PASSWORD,"Synthetic "+role,name+"@example.test",role);}
    private String token(User user)throws Exception{return send("POST","/api/v1/auth/login",null,Map.of("username",user.username().value(),"password",PASSWORD),200).get("accessToken").asText();}
    private String path(String suffix){return "/api/v1/cases/"+caseId+suffix;}
    private JsonNode send(String verb,String path,String token,Object body,int expected)throws Exception {
        var builder=switch(verb){case "POST"->post(path);case "PATCH"->patch(path);case "DELETE"->delete(path);default->get(path);};
        if(token!=null)builder.header("Authorization","Bearer "+token);
        if(body!=null)builder.contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(body));
        var result=mvc.perform(builder).andReturn();assertThat(result.getResponse().getStatus()).as(verb+" "+path+": "+result.getResponse().getContentAsString()).isEqualTo(expected);
        String content=result.getResponse().getContentAsString();return content.isBlank()?mapper.createObjectNode():mapper.readTree(content);
    }
    private long document(String category,String title)throws Exception {
        var result=mvc.perform(multipart(path("/documents")).file(new MockMultipartFile("file","synthetic.pdf","application/pdf",
                ("%PDF-1.4\nSynthetic-only "+title).getBytes(StandardCharsets.UTF_8))).param("category",category).param("title",title).header("Authorization","Bearer "+io)).andReturn();
        assertThat(result.getResponse().getStatus()).isEqualTo(200);return mapper.readTree(result.getResponse().getContentAsString()).get("documentId").asLong();
    }
    private Map<String,Object> scenario(String name,Long previous,String basis,int treatment,int pain) {
        var input=new LinkedHashMap<String,Object>();input.put("head","TREATMENT_EXPENSES");input.put("amount",treatment);input.put("basis",basis);input.put("explanation","Supplied source; no independent verification implied");
        if(basis.equals("EVIDENCE_LINKED")){input.put("documentId",source);input.put("versionNumber",1);}
        var request=new LinkedHashMap<String,Object>();request.put("name",name);request.put("victimPersonId",claimant);request.put("previousComputationId",previous);
        request.put("methodNote","Sum of entered heads. Legal rules and assumptions require recorded review.");request.put("inputs",List.of(input,Map.of(
                "head","PAIN_AND_SUFFERING","amount",pain,"basis","ASSUMPTION","explanation","Explicit assessment from supplied order; no formula inferred")));return request;
    }
    private JsonNode save(String name,Long previous,String basis,int treatment,int pain)throws Exception{return send("POST",path("/compensation/scenarios"),clerk,scenario(name,previous,basis,treatment,pain),200);}
    private JsonNode draft(long computation)throws Exception{return send("POST",path("/awards"),clerk,Map.of("computationId",computation,"basis","CONSENT","reasons","Recorded reasoned injury assessment पुरावा"),200);}
    private long order()throws Exception {
        long doc=document("FORM_PDF","Synthetic certified AWARD order");
        long order=send("POST",path("/orders"),clerk,Map.of("orderType","AWARD","title","Synthetic operative award","orderDate","2026-10-23",
                "reasonedText","Synthetic entered principal and INR 10 interest. Domain validation remains explicit."),201).get("id").asLong();
        send("PATCH","/api/v1/orders/"+order+"/pronounce",clerk,Map.of("pronouncedDate","2026-10-23","pronouncedBy","Synthetic Tribunal"),200);
        send("PATCH","/api/v1/orders/"+order+"/certified-copy",clerk,Map.of("documentId",doc),200);return doc;
    }
    private Map<String,Object> review(int revision,long order) {return Map.of("expectedDraftRevision",revision,"decision","APPROVE","reviewNote","Source and heads reviewed",
            "assumptionsDecision","Explicit assumptions accepted for this synthetic order only","interestAmount",10,"interestExplanation","INR 10 explicitly entered from operative order",
            "orderDocumentId",order,"orderVersionNumber",1);}
    private Map<String,Object> finalization(int revision,long review){return Map.of("awardDate","2026-10-23","interestAmount",10,"expectedDraftRevision",revision,"reviewId",review);}
    private long finalizedAward()throws Exception {
        var computation=save("Operative award assessment",null,"EVIDENCE_LINKED",100,20);long award=draft(computation.get("id").asLong()).get("id").asLong();
        send("POST",path("/workflow/transitions"),clerk,Map.of("targetStatus","CONSENT_AWARD","reason","Recorded consent"),200);
        long review=send("POST","/api/v1/awards/"+award+"/reviews",clerk,review(1,order()),200).get("id").asLong();
        send("PATCH","/api/v1/awards/"+award+"/finalize",clerk,finalization(1,review),200);return award;
    }
    @Test void namedScenariosReopenAndAppendRevisionsWithImmutableEvidenceSnapshots()throws Exception {
        var first=save("Evidence",null,"EVIDENCE_LINKED",100,20);var second=save("Comparison",null,"ASSUMPTION",120,30);
        var revised=save("Evidence",first.get("id").asLong(),"EVIDENCE_LINKED",110,20);
        assertThat(first.get("total").asText()).isEqualTo("120.00");assertThat(second.get("total").asText()).isEqualTo("150.00");assertThat(revised.get("scenario").get("revision").asInt()).isEqualTo(2);
        var rows=send("GET",path("/compensation"),clerk,null,200);assertThat(rows).hasSize(3);
        assertThat(rows.get(0).get("scenario").get("inputs").get(0).get("contentHash").asText()).hasSize(64);
        send("POST",path("/compensation/scenarios"),clerk,scenario("Evidence",first.get("id").asLong(),"EVIDENCE_LINKED",999,1),400);
        assertThat(jdbc.queryForObject("select count(*) from compensation_computations where case_id=?",Integer.class,caseId)).isEqualTo(3);
    }
    @Test void missingEvidenceAndStaleDraftOrScenarioCannotAdvanceAward()throws Exception {
        var computation=save("Incomplete",null,"MISSING_EVIDENCE",100,20);long award=draft(computation.get("id").asLong()).get("id").asLong();
        send("POST",path("/workflow/transitions"),clerk,Map.of("targetStatus","CONSENT_AWARD","reason","Recorded route"),200);
        long doc=order();send("POST","/api/v1/awards/"+award+"/reviews",clerk,review(1,doc),400);
        var revised=save("Incomplete",computation.get("id").asLong(),"EVIDENCE_LINKED",100,20);
        send("PATCH","/api/v1/awards/"+award+"/draft",clerk,Map.of("expectedDraftRevision",1,"computationId",revised.get("id").asLong(),"basis","CONSENT","reasons","Resolved source"),200);
        long review=send("POST","/api/v1/awards/"+award+"/reviews",clerk,review(2,doc),200).get("id").asLong();
        send("PATCH","/api/v1/awards/"+award+"/finalize",clerk,finalization(1,review),400);
        save("Incomplete",revised.get("id").asLong(),"EVIDENCE_LINKED",110,20);
        send("PATCH","/api/v1/awards/"+award+"/finalize",clerk,finalization(2,review),400);
        assertThat(jdbc.queryForObject("select status from awards where id=?",String.class,award)).isEqualTo("DRAFT");
        assertThat(jdbc.queryForObject("select count(*) from award_draft_history where award_id=?",Integer.class,award)).isEqualTo(2);
    }
    @Test void currentAccountAndCrossCaseAuthorizationRemainAuthoritative()throws Exception {
        var c=save("Evidence",null,"EVIDENCE_LINKED",100,20);long award=draft(c.get("id").asLong()).get("id").asLong();
        send("GET",path("/compensation/context"),otherIo,null,403);send("POST",path("/compensation/scenarios"),io,scenario("Denied",null,"ASSUMPTION",1,1),403);
        send("POST",path("/workflow/transitions"),clerk,Map.of("targetStatus","CONSENT_AWARD","reason","Recorded route"),200);
        long doc=order();send("POST","/api/v1/awards/"+award+"/reviews",admin,review(1,doc),403);
        long review=send("POST","/api/v1/awards/"+award+"/reviews",clerk,review(1,doc),200).get("id").asLong();
        send("PATCH","/api/v1/awards/"+award+"/finalize",admin,finalization(1,review),403);
        jdbc.update("update users set role_id=(select id from roles where role_name='ADMIN') where id=?",clerkAccount.id());
        send("PATCH","/api/v1/awards/"+award+"/finalize",clerk,finalization(1,review),403);
        jdbc.update("update users set enabled=false where id=?",clerkAccount.id());
        send("PATCH","/api/v1/awards/"+award+"/finalize",clerk,finalization(1,review),401);
        assertThat(jdbc.queryForObject("select status from awards where id=?",String.class,award)).isEqualTo("DRAFT");
    }
    @Test void finalizationRechecksClaimantRoleAndEvidenceAvailability()throws Exception {
        var c=save("Evidence",null,"EVIDENCE_LINKED",100,20);long award=draft(c.get("id").asLong()).get("id").asLong();
        send("POST",path("/workflow/transitions"),clerk,Map.of("targetStatus","CONSENT_AWARD","reason","Recorded route"),200);
        long doc=order();long review=send("POST","/api/v1/awards/"+award+"/reviews",clerk,review(1,doc),200).get("id").asLong();
        jdbc.update("delete from case_stakeholders where case_id=? and person_id=? and role='CLAIMANT'",caseId,claimant);
        send("PATCH","/api/v1/awards/"+award+"/finalize",clerk,finalization(1,review),400);
        jdbc.update("insert into case_stakeholders(case_id,person_id,role) values(?,?,'CLAIMANT')",caseId,claimant);
        jdbc.update("update documents set status='ARCHIVED' where id=?",source);
        send("PATCH","/api/v1/awards/"+award+"/finalize",clerk,finalization(1,review),400);
        assertThat(jdbc.queryForObject("select finalized from compensation_computations where id=?",Boolean.class,c.get("id").asLong())).isFalse();
    }
    @Test void orderInterestDepositAllocationAndPaymentProofReconcileAsDistinctValues()throws Exception {
        long award=finalizedAward();String base="/api/v1/awards/"+award;
        send("POST",base+"/protection",clerk,Map.of("protectedAmount",40,"instrument","Supplied FDR direction"),200);
        send("POST",base+"/deposit",clerk,Map.of("amount",120,"depositedAt","2026-10-23"),200);
        assertThat(send("GET",base+"/finance",clerk,null,200).get("depositStatus").asText()).isEqualTo("PARTIAL");
        send("POST",base+"/disbursement",clerk,List.of(Map.of("claimantPersonId",claimant,"releasedAmount",90,"protectedAmount",40)),400);
        send("POST",base+"/deposit",clerk,Map.of("amount",10,"depositedAt","2026-10-24"),200);
        send("POST",base+"/disbursement",clerk,List.of(Map.of("claimantPersonId",claimant,"releasedAmount",90,"protectedAmount",40)),200);
        assertThat(jdbc.queryForObject("select status from awards where id=?",String.class,award)).isEqualTo("DISBURSEMENT_PENDING");
        send("POST",base+"/payments",clerk,Map.of("recipientPersonId",claimant,"recipientName","Synthetic claimant","amount",90,"paidOn","2026-10-24",
                "payer","Synthetic payer","paymentMethod","NEFT","paymentReference","RUN2-UTR","evidenceDocumentId",source,"evidenceVersionNumber",1),200);
        send("POST",base+"/reconcile",clerk,Map.of(),200);
        assertThat(jdbc.queryForObject("select status from awards where id=?",String.class,award)).isEqualTo("DISBURSEMENT_PENDING");
        send("POST",base+"/macad-instruments",clerk,Map.of("orderReference","Synthetic order passage","instrument","Supplied FDR","principalAmount",40,
                "openedOn","2026-10-24","terms",List.of(Map.of("sequenceNo",1,"dueDate","2027-10-24","amount",40,"description","Supplied single term"))),200);
        send("POST",base+"/reconcile",clerk,Map.of(),200);
        var f=send("GET",base+"/finance",clerk,null,200);assertThat(f.get("principal").decimalValue()).isEqualByComparingTo("120");
        assertThat(f.get("orderInterest").decimalValue()).isEqualByComparingTo("10");assertThat(f.get("deposited").decimalValue()).isEqualByComparingTo("130");
        assertThat(f.get("evidencedPaid").decimalValue()).isEqualByComparingTo("90");assertThat(f.get("protectedAmount").decimalValue()).isEqualByComparingTo("40");assertThat(f.get("depositEntries")).hasSize(2);
        assertThat(jdbc.queryForObject("select status from awards where id=?",String.class,award)).isEqualTo("DISBURSED");
        long computation=send("GET",base,clerk,null,200).get("computationId").asLong();
        send("POST",path("/compensation/scenarios"),clerk,scenario("Operative award assessment",computation,"EVIDENCE_LINKED",999,1),400);
    }
    @Test void savedComputationReportsAndSubmittedSummariesPreserveFullUnicodeAndVersion()throws Exception {
        var c=save("Evidence",null,"EVIDENCE_LINKED",100,20);long id=c.get("id").asLong();
        String first=html("/api/v1/compensation/"+id+"/report?format=html");save("Evidence",id,"EVIDENCE_LINKED",200,20);
        assertThat(html("/api/v1/compensation/"+id+"/report?format=html")).isEqualTo(first);
        long award=finalizedAward();String base="/api/v1/awards/"+award;
        send("POST",path("/forms/XIV"),clerk,Map.of("payload",Map.of("recordedOn","2026-10-24","summary","Supplied written submission पुरावा")),201);
        var xvi=send("POST",base+"/summaries/XVI",clerk,Map.of(),201);send("POST",base+"/summaries/XVI",clerk,Map.of(),409);
        var content=send("GET","/api/v1/forms/"+xvi.get("id").asLong()+"/content",clerk,null,200);
        assertThat(content.get("computation").get("id").asLong()).isEqualTo(send("GET",base,clerk,null,200).get("computationId").asLong());
        assertThat(html(base+"/report?format=html")).contains("पुरावा","Saved computation #","order-entered interest");
        send("POST",base+"/summaries/XVII",admin,Map.of(),403);
        send("POST",base+"/summaries/XVII",clerk,Map.of(),201);
    }
    private String html(String path)throws Exception {
        var result=mvc.perform(get(path).header("Authorization","Bearer "+clerk)).andReturn();assertThat(result.getResponse().getStatus()).isEqualTo(200);
        return new String(result.getResponse().getContentAsByteArray(),StandardCharsets.UTF_8);
    }
    @Test void repositoryRejectsOverwritingAnAlreadyRecordedComputation()throws Exception {
        long id=save("Immutable",null,"EVIDENCE_LINKED",100,20).get("id").asLong();
        var original=computations.findById(id).orElseThrow();
        var replacement=com.tribunaltrack.compensation.domain.model.CompensationComputation.rehydrate(id,caseId,claimant,original.caseType(),
                List.of(new com.tribunaltrack.compensation.domain.model.CompensationLineItem(
                        com.tribunaltrack.compensation.domain.vo.CompensationHead.TREATMENT_EXPENSES,com.tribunaltrack.shared.vo.Money.inr(999))),
                com.tribunaltrack.shared.vo.Money.inr(999),original.calculatedAt(),false,original.scenario());
        assertThatThrownBy(()->new org.springframework.transaction.support.TransactionTemplate(transactions).execute(s->computations.save(replacement)))
                .isInstanceOf(com.tribunaltrack.shared.exception.ValidationException.class);
        assertThat(computations.findById(id).orElseThrow().total()).isEqualTo(original.total());
    }
}
