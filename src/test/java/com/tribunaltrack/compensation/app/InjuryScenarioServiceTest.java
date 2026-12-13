package com.tribunaltrack.compensation.app;

import com.tribunaltrack.caseregistry.app.CaseAccessService;
import com.tribunaltrack.caseregistry.domain.model.*;
import com.tribunaltrack.caseregistry.domain.repository.*;
import com.tribunaltrack.caseregistry.domain.vo.*;
import com.tribunaltrack.compensation.api.dto.InjuryScenarioRequest;
import com.tribunaltrack.compensation.domain.model.*;
import com.tribunaltrack.compensation.domain.repository.CompensationComputationRepository;
import com.tribunaltrack.compensation.domain.vo.*;
import com.tribunaltrack.documents.domain.model.DocumentVersion;
import com.tribunaltrack.documents.domain.vo.*;
import com.tribunaltrack.shared.exception.*;
import com.tribunaltrack.shared.vo.Money;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.context.ApplicationEventPublisher;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class InjuryScenarioServiceTest {
    private final CaseAccessService access=mock(CaseAccessService.class);
    private final CompensationAuthorization authorization=mock(CompensationAuthorization.class);
    private final CompensationComputationRepository computations=mock(CompensationComputationRepository.class);
    private final PersonRepository persons=mock(PersonRepository.class);
    private final CaseStakeholderRepository stakeholders=mock(CaseStakeholderRepository.class);
    private final CompensationEvidenceService evidence=mock(CompensationEvidenceService.class);
    private final InjuryScenarioService service=new InjuryScenarioService(access,authorization,computations,persons,stakeholders,
            evidence,new InjuryCompensationCalculator(),mock(ApplicationEventPublisher.class));
    private Person person;
    private final List<CompensationComputation> saved=new ArrayList<>();
    @BeforeEach void fixture() {
        var c=mock(com.tribunaltrack.caseregistry.domain.model.Case.class);when(c.natureOfAccident()).thenReturn(NatureOfAccident.INJURY);
        when(access.requireCaseForUpdate(1L)).thenReturn(c);
        person=Person.rehydrate(2L,1L,PersonName.of("Synthetic injured claimant"),null,null,null,null,
                VerificationStatus.VERIFIED,Instant.now(),9L);
        when(persons.findById(2L)).thenReturn(Optional.of(person));
        when(stakeholders.findByCaseId(1L)).thenReturn(List.of(CaseStakeholder.of(1L,2L,StakeholderRole.CLAIMANT)));
        when(computations.findByCaseId(1L)).thenAnswer(i->List.copyOf(saved));
        when(computations.save(any())).thenAnswer(i->{var v=(CompensationComputation)i.getArgument(0);
            var result=CompensationComputation.rehydrate(10L+saved.size(),v.caseId(),v.victimPersonId(),v.caseType(),v.items(),v.total(),v.calculatedAt(),v.finalized(),v.scenario());
            saved.add(result);return result;});
        when(evidence.require(1L,3L,2,null,false)).thenReturn(new DocumentVersion(4L,3L,2,"source.pdf","application/pdf",10,
                new StorageKey("synthetic/source"),new ContentHash("b".repeat(64)),9L,Instant.now()));
    }
    private InjuryScenarioRequest request(String name,Long previous,InjuryScenario.Basis basis) {
        return new InjuryScenarioRequest(name,2L,previous,"Sum of supplied heads; no formula or legal rule inferred",
                List.of(new InjuryScenarioRequest.Input(CompensationHead.TREATMENT_EXPENSES,new BigDecimal("100.25"),basis,
                        "Supplied bill or explicit assessment",basis==InjuryScenario.Basis.EVIDENCE_LINKED?3L:null,
                        basis==InjuryScenario.Basis.EVIDENCE_LINKED?2:null)));
    }
    @Test void twoNamedScenariosAndRevisionsRetainAllPriorAmountsAndPinnedBasis() {
        var first=service.save(1L,request("Evidence assessment",null,InjuryScenario.Basis.EVIDENCE_LINKED));
        var second=service.save(1L,request("Alternative assessment",null,InjuryScenario.Basis.ASSUMPTION));
        var revision=service.save(1L,request("Evidence assessment",first.id(),InjuryScenario.Basis.EVIDENCE_LINKED));
        assertEquals(3,saved.size());assertEquals(1,first.scenario().revision());assertEquals(1,second.scenario().revision());
        assertEquals(2,revision.scenario().revision());assertEquals(first.id(),revision.scenario().previousComputationId());
        assertEquals(Money.inr(new BigDecimal("100.25")),first.total());assertEquals("b".repeat(64),first.scenario().inputs().get(0).contentHash());
    }
    @Test void staleSaveCannotOverwriteRecordedRevision() {
        var first=service.save(1L,request("Scenario",null,InjuryScenario.Basis.ASSUMPTION));
        service.save(1L,request("Scenario",first.id(),InjuryScenario.Basis.ASSUMPTION));
        assertThrows(ValidationException.class,()->service.save(1L,request("Scenario",first.id(),InjuryScenario.Basis.ASSUMPTION)));
        assertEquals(2,saved.size());
    }
    @Test void finalizedScenarioAllowsOnlyNewNamedScenario() {
        var first=service.save(1L,request("Scenario",null,InjuryScenario.Basis.ASSUMPTION));first.finalizeComputation();
        assertThrows(ValidationException.class,()->service.save(1L,request("Scenario",first.id(),InjuryScenario.Basis.ASSUMPTION)));
        assertDoesNotThrow(()->service.save(1L,request("Comparison",null,InjuryScenario.Basis.ASSUMPTION)));
    }
    @Test void caseAndPermissionDenialHappensBeforePersistence() {
        doThrow(new AuthorizationException("Revoked calculation grant")).when(authorization).require("COMPENSATION_CALCULATE");
        assertThrows(AuthorizationException.class,()->service.save(1L,request("Denied",null,InjuryScenario.Basis.ASSUMPTION)));
        assertTrue(saved.isEmpty());
    }
    @Test void foreignClaimantAndRemovedRoleAreRejected() {
        when(persons.findById(2L)).thenReturn(Optional.of(Person.rehydrate(2L,99L,PersonName.of("Foreign"),null,null,null,null,
                VerificationStatus.VERIFIED,Instant.now(),9L)));
        assertThrows(ValidationException.class,()->service.save(1L,request("Denied",null,InjuryScenario.Basis.ASSUMPTION)));
        when(persons.findById(2L)).thenReturn(Optional.of(person));when(stakeholders.findByCaseId(1L)).thenReturn(List.of());
        assertThrows(ValidationException.class,()->service.save(1L,request("Denied",null,InjuryScenario.Basis.ASSUMPTION)));
    }
    @Test void missingEvidenceCanBeSavedButCannotBeApproved() {
        var c=service.save(1L,request("Incomplete",null,InjuryScenario.Basis.MISSING_EVIDENCE));
        assertThrows(ValidationException.class,()->service.requireFinalizable(c));
    }
    @Test void approvalRechecksClaimantVerificationRoleAndLatestRevision() {
        var first=service.save(1L,request("Scenario",null,InjuryScenario.Basis.ASSUMPTION));
        person.updateDetails(person.name(),null,null,null,null);
        assertThrows(ValidationException.class,()->service.requireFinalizable(first));person.verify(9L,Instant.now());
        when(stakeholders.findByCaseId(1L)).thenReturn(List.of());assertThrows(ValidationException.class,()->service.requireFinalizable(first));
        when(stakeholders.findByCaseId(1L)).thenReturn(List.of(CaseStakeholder.of(1L,2L,StakeholderRole.CLAIMANT)));
        service.save(1L,request("Scenario",first.id(),InjuryScenario.Basis.ASSUMPTION));
        assertThrows(ValidationException.class,()->service.requireFinalizable(first));
    }
    @Test void invalidAmountsUnsupportedOrDuplicateHeadsAreRejected() {
        for(var amount:List.of(new BigDecimal("-1.00"),new BigDecimal("1.001"))) {
            var invalid=new InjuryScenarioRequest("Invalid",2L,null,"Supplied heads",List.of(new InjuryScenarioRequest.Input(
                    CompensationHead.TREATMENT_EXPENSES,amount,InjuryScenario.Basis.ASSUMPTION,"Assessment",null,null)));
            assertThrows(ValidationException.class,()->service.save(1L,invalid));
        }
        var head=request("Duplicate",null,InjuryScenario.Basis.ASSUMPTION).inputs().get(0);
        assertThrows(ValidationException.class,()->service.save(1L,new InjuryScenarioRequest("Duplicate",2L,null,"Basis",List.of(head,head))));
        assertThrows(ValidationException.class,()->service.save(1L,new InjuryScenarioRequest("Death head",2L,null,"Basis",List.of(
                new InjuryScenarioRequest.Input(CompensationHead.INCOME,BigDecimal.TEN,InjuryScenario.Basis.ASSUMPTION,"No formula",null,null)))));
    }
}
