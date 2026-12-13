package com.tribunaltrack.workbench.api;

import com.tribunaltrack.forms.domain.model.*;
import com.tribunaltrack.forms.domain.repository.*;
import com.tribunaltrack.forms.domain.vo.*;
import com.tribunaltrack.identity.app.UserAdminService;
import com.tribunaltrack.identity.domain.model.User;
import com.tribunaltrack.support.PostgresIntegrationTest;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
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

/** HTTP/JWT and real persistence on an explicitly guarded, non-reusable synthetic PostgreSQL database. */
@SpringBootTest @AutoConfigureMockMvc @Testcontainers
class WorkbenchReadIT {
    @Container private static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("tribunaltrack_run3_workbench_only").withUsername("run3_workbench").withPassword("synthetic-test-only").withReuse(false);
    @DynamicPropertySource static void properties(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", () -> {
            if (Set.of(5432,55432).contains(POSTGRES.getMappedPort(5432))) throw new IllegalStateException("Reserved database port");
            return POSTGRES.getJdbcUrl();
        });
        r.add("spring.datasource.username",POSTGRES::getUsername); r.add("spring.datasource.password",POSTGRES::getPassword);
        r.add("security.jwt.private-key-location",()->"classpath:keys/test-private.pem"); r.add("security.jwt.public-key-location",()->"classpath:keys/test-public.pem");
        r.add("security.pii.encryption-key",()->PostgresIntegrationTest.TEST_PII_ENCRYPTION_KEY);
        r.add("security.identity.rate-limit.enabled",()->"false"); r.add("app.bootstrap.initial-user.enabled",()->"false"); r.add("app.documents.storage.type",()->"memory");
    }
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired JdbcTemplate jdbc;
    @Autowired UserAdminService accounts;
    @Autowired FormSubmissionRepository submissions;
    @Autowired FormCopyRepository copies;
    private static final String PASSWORD="Run3-Synthetic-1";
    private User ioAccount,ownerAccount,insurerAccount,slsaAccount;
    private String io,otherIo,owner,insurer,secondInsurer,slsa;
    private long caseId,foreignCase,policyId,secondPolicy,insurerLink,ownerLink,slsaLink;
    @BeforeEach void fixture() throws Exception {
        assertThat(jdbc.queryForObject("select current_database()",String.class)).isEqualTo("tribunaltrack_run3_workbench_only");
        assertThat(POSTGRES.getMappedPort(5432)).isNotIn(5432,55432);
        System.out.println("RUN3_ISOLATION database=tribunaltrack_run3_workbench_only port="+POSTGRES.getMappedPort(5432)+" container="+POSTGRES.getContainerId());
        ioAccount=account("IO");io=token(ioAccount);otherIo=token(account("IO"));
        ownerAccount=account("OWNER");owner=token(ownerAccount);
        insurerAccount=account("INSURANCE_OFFICER");insurer=token(insurerAccount);var otherInsurer=account("INSURANCE_OFFICER");secondInsurer=token(otherInsurer);
        slsaAccount=account("SLSA_REP");slsa=token(slsaAccount);
        caseId=createCase(io);foreignCase=createCase(otherIo);
        long person=send("POST",path("/stakeholders"),io,Map.of("role","OWNER","name","Synthetic Owner"),201).get("id").asLong();
        send("POST",path("/stakeholders/persons/"+person+"/verify"),io,Map.of(),200);
        ownerLink=assign(ownerAccount,"OWNER",person,null);
        long vehicle=send("POST",path("/vehicles"),io,Map.of("registrationNumber","R3"+UUID.randomUUID().toString().substring(0,8),"offending",true,"ownerPersonId",person),201).get("id").asLong();
        policyId=policy(vehicle,"Synthetic first insurer");secondPolicy=policy(vehicle,"Synthetic second insurer");
        insurerLink=assign(insurerAccount,"INSURER",null,policyId);assign(otherInsurer,"INSURER",null,secondPolicy);
        slsaLink=assign(slsaAccount,"SLSA",null,null);
    }
    @Test void ioLandingAndTowerAreStrictlyCaseScoped() throws Exception {
        var work=read("/api/v1/work/me",io);
        assertThat(work.get("cases")).hasSize(1);assertThat(work.get("cases").get(0).get("id").asLong()).isEqualTo(caseId);
        assertThat(read(path("/control-tower"),io).get("caseRecord").get("status").asText()).isEqualTo("REGISTERED");
        send("GET","/api/v1/cases/"+foreignCase+"/control-tower",io,null,403);
    }
    @Test void ownerFormMetadataAndCopiesRemainAuthorAndRecipientScoped() throws Exception {
        long own=form(FormNumber.III,ownerAccount.id(),null), other=form(FormNumber.VI,ioAccount.id(),null);
        copy(other,ownerAccount.id());copy(own,slsaAccount.id());
        var result=read(path("/control-tower"),owner);
        assertThat(section(result,"FORMS").get("records")).hasSize(1);
        assertThat(section(result,"FORMS").get("records").get(0).get("key").asText()).isEqualTo("FORM:"+own);
        assertThat(section(result,"COPIES").get("records")).hasSize(1);
        assertThat(section(result,"AWARDS").get("records")).isEmpty();
    }
    @Test void insurerProjectionDoesNotLeakAnotherPolicyResponseOrDocuments() throws Exception {
        long response=form(FormNumber.XI,insurerAccount.id(),policyId);
        long doc=document();send("PATCH","/api/v1/documents/"+doc+"/visibility",io,Map.of("visibility","ASSIGNED_INSURER_POLICY","insurancePolicyId",policyId),200);
        var first=read(path("/control-tower"),insurer);
        assertThat(section(first,"FORMS").get("records")).hasSize(1);assertThat(section(first,"DOCUMENTS").get("records")).hasSize(1);
        var second=read(path("/control-tower"),secondInsurer);
        assertThat(section(second,"FORMS").get("records")).isEmpty();assertThat(section(second,"DOCUMENTS").get("records")).isEmpty();
        var action=stream(second.get("actions")).filter(a->a.get("link").hasNonNull("formNumber")&&a.get("link").get("formNumber").asText().equals("XI")).findFirst().orElseThrow();
        assertThat(action.get("state").asText()).isEqualTo("BLOCKED");assertThat(action.get("link").get("policyId").asLong()).isEqualTo(secondPolicy);
        assertThat(action.get("reason").asText()).contains("single-form-per-case");
        send("GET","/api/v1/forms/"+response,secondInsurer,null,404);
    }
    @Test void assignmentRevocationImmediatelyRemovesCaseWorkButPreservesAddressedCopy() throws Exception {
        long form=form(FormNumber.VII,ioAccount.id(),null);long copy=copy(form,slsaAccount.id());
        assertThat(read("/api/v1/work/me",slsa).get("cases")).hasSize(1);
        send("DELETE",path("/participants/"+slsaLink),io,null,200);
        send("GET",path("/control-tower"),slsa,null,403);
        var work=read("/api/v1/work/me",slsa);assertThat(work.get("cases")).isEmpty();
        assertThat(stream(work.get("items")).anyMatch(i->i.get("link").get("section").asText().equals("RECEIVED_COPIES")
                && i.get("link").get("resourceId").asLong()==copy)).isTrue();
        send("PATCH","/api/v1/copies/"+copy+"/acknowledge",slsa,Map.of(),200);
        send("PATCH","/api/v1/copies/"+copy+"/acknowledge",owner,Map.of(),403);
    }
    @Test void disabledAndRoleChangedAccountsCannotReuseTheirToken() throws Exception {
        jdbc.update("update users set enabled=false where id=?",insurerAccount.id());
        send("GET","/api/v1/work/me",insurer,null,401);
        jdbc.update("update users set role_id=(select id from roles where role_name='OWNER') where id=?",slsaAccount.id());
        send("GET",path("/control-tower"),slsa,null,403);
        assertThat(read("/api/v1/work/me",slsa).get("cases")).isEmpty();
    }
    @Test void permissionRevocationRemovesProtectedSectionAtReadTime() throws Exception {
        form(FormNumber.III,ownerAccount.id(),null);
        jdbc.update("delete from role_permissions where role_id=(select id from roles where role_name='OWNER') and permission_id=(select id from permissions where code='FORM_READ')");
        try {
            var result=read(path("/control-tower"),owner);
            assertThat(section(result,"FORMS").get("records")).isEmpty();assertThat(section(result,"FORMS").get("unavailableReason").asText()).contains("FORM_READ");
            assertThat(stream(result.get("metrics")).anyMatch(m->m.get("label").asText().equals("Submitted forms"))).isFalse();
        } finally {
            jdbc.update("insert into role_permissions(role_id,permission_id) select r.id,p.id from roles r cross join permissions p where r.role_name='OWNER' and p.code='FORM_READ' on conflict do nothing");
        }
    }
    @Test void exactDocumentVersionsAndPersistedTimelineSurviveReload() throws Exception {
        long document=document();
        mvc.perform(multipart("/api/v1/documents/"+document+"/versions").file(new MockMultipartFile("file","revision.pdf","application/pdf",
                "%PDF-1.4 synthetic revision".getBytes(StandardCharsets.UTF_8))).header("Authorization","Bearer "+io)).andReturn();
        var first=read(path("/control-tower"),io);var second=read(path("/control-tower"),io);
        var rows=section(first,"DOCUMENTS").get("records");assertThat(rows).hasSize(2);
        assertThat(section(second,"DOCUMENTS").get("records")).isEqualTo(rows);
        assertThat(stream(rows).map(r->r.get("link").get("versionNumber").asInt()).toList()).containsExactlyInAnyOrder(1,2);
        assertThat(stream(first.get("timeline")).anyMatch(e->e.get("key").asText().equals("DOCUMENT:"+document+":1"))).isTrue();
    }
    private User account(String role){return accounts.provision("r3."+UUID.randomUUID().toString().substring(0,12),PASSWORD,"Synthetic "+role,null,role);}
    private String token(User account)throws Exception{return send("POST","/api/v1/auth/login",null,Map.of("username",account.username().value(),"password",PASSWORD),200).get("accessToken").asText();}
    private long createCase(String token)throws Exception{return send("POST","/api/v1/cases",token,Map.of("firNumber","R3-"+UUID.randomUUID(),"policeStation","Synthetic station",
            "accidentDate","2026-10-22","natureOfAccident","INJURY","accidentPlace","Synthetic junction"),201).get("id").asLong();}
    private long policy(long vehicle,String insurer)throws Exception{return send("POST",path("/insurance"),io,Map.of("vehicleId",vehicle,"policyNumber","R3-"+UUID.randomUUID(),"period","Synthetic 2026","insurerName",insurer),201).get("id").asLong();}
    private long assign(User account,String role,Long person,Long policy)throws Exception{
        Map<String,Object> request=new LinkedHashMap<>();request.put("userId",account.id());request.put("participantRole",role);
        if(person!=null)request.put("personId",person);if(policy!=null)request.put("insurancePolicyId",policy);
        return send("POST",path("/participants"),io,request,201).get("id").asLong();
    }
    private long form(FormNumber number,long actor,Long policy){return submissions.save(FormSubmission.submit(caseId,number,"{\"syntheticReadFixture\":true}",actor,Instant.now(),policy)).id();}
    private long copy(long form,long recipient){return copies.save(FormCopy.internal(form,caseId,recipient,"Synthetic recipient").markDelivered(Instant.now())).id();}
    private long document()throws Exception{
        var result=mvc.perform(multipart(path("/documents")).file(new MockMultipartFile("file","source.pdf","application/pdf","%PDF-1.4 synthetic provenance".getBytes(StandardCharsets.UTF_8)))
                .param("category","MEDICAL_RECORD").param("title","Synthetic source").header("Authorization","Bearer "+io)).andReturn();
        assertThat(result.getResponse().getStatus()).isEqualTo(200);return mapper.readTree(result.getResponse().getContentAsString()).get("documentId").asLong();
    }
    private String path(String suffix){return "/api/v1/cases/"+caseId+suffix;}
    private JsonNode read(String path,String token)throws Exception{return send("GET",path,token,null,200);}
    private JsonNode send(String verb,String path,String token,Object body,int expected)throws Exception{
        var request= switch(verb){case "POST"->post(path);case "PATCH"->patch(path);case "DELETE"->delete(path);default->get(path);};
        if(token!=null)request.header("Authorization","Bearer "+token);
        if(body!=null)request.contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(body));
        var result=mvc.perform(request).andReturn();assertThat(result.getResponse().getStatus()).as(verb+" "+path+": "+result.getResponse().getContentAsString()).isEqualTo(expected);
        return mapper.readTree(result.getResponse().getContentAsString());
    }
    private JsonNode section(JsonNode tower,String key){return stream(tower.get("sections")).filter(s->s.get("key").asText().equals(key)).findFirst().orElseThrow();}
    private static java.util.stream.Stream<JsonNode> stream(JsonNode array){return java.util.stream.StreamSupport.stream(array.spliterator(),false);}
}
