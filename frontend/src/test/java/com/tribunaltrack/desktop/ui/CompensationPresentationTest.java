package com.tribunaltrack.desktop.ui;

import com.tribunaltrack.desktop.api.compensation.CompensationApi.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CompensationPresentationTest {
    private Computation computation(Long caseId,Long claimant,String basis,BigDecimal amount) {
        return new Computation(44L,caseId,claimant,"INJURY",Map.of("TREATMENT_EXPENSES",amount),amount,Instant.now(),false,
                new Scenario("Evidence",1,null,"Entered heads",List.of(new Input("TREATMENT_EXPENSES",amount,basis,"Supplied basis",18L,2,"saved-hash"))));
    }
    @Test void comparisonUsesSavedHeadsTotalsAndBasisWithoutLegalRecalculation() {
        var lines=CompensationPresentation.compare(computation(5L,33L,"EVIDENCE_LINKED",new BigDecimal("100.25")),
                computation(5L,33L,"ASSUMPTION",new BigDecimal("125.50")));
        assertEquals(new BigDecimal("25.25"),lines.get(0).difference());assertEquals(new BigDecimal("25.25"),lines.get(1).difference());
        assertTrue(lines.get(0).firstBasis().contains("document #18 v2"));assertTrue(lines.get(0).secondBasis().contains("assumption"));
    }
    @Test void crossCaseAndDifferentClaimantComparisonIsRejected() {
        var first=computation(5L,33L,"ASSUMPTION",BigDecimal.TEN);
        assertThrows(IllegalArgumentException.class,()->CompensationPresentation.compare(first,computation(6L,33L,"ASSUMPTION",BigDecimal.TEN)));
        assertThrows(IllegalArgumentException.class,()->CompensationPresentation.compare(first,computation(5L,34L,"ASSUMPTION",BigDecimal.TEN)));
    }
    @Test void unrecordedAndMissingEvidenceValuesAreExplicit() {
        assertEquals("Not recorded",CompensationPresentation.money(null));assertEquals("INR 10.00",CompensationPresentation.money(BigDecimal.TEN));
        assertTrue(CompensationPresentation.basis(computation(5L,33L,"MISSING_EVIDENCE",BigDecimal.TEN),"TREATMENT_EXPENSES").contains("missing evidence"));
        assertTrue(CompensationPresentation.compare(null,null).isEmpty());
    }
    @Test void evidenceChoiceUsesVersionAndRestrictsOperativeOrders() {
        var context=new Context("INJURY","INQUIRY","FIR",List.of(),List.of(new EvidenceOption(18L,2,"Bill","MEDICAL_RECORD","hash",false),
                new EvidenceOption(20L,3,"Certified award","FORM_PDF","hash2",true)),List.of(),List.of());
        assertEquals(1,InjuryScenarioDialog.evidenceChoices(context,true).size());
        assertEquals(3,InjuryScenarioDialog.findEvidence(context,"20:3").versionNumber());
        assertThrows(IllegalArgumentException.class,()->InjuryScenarioDialog.findEvidence(context,"20:2"));
    }
}
