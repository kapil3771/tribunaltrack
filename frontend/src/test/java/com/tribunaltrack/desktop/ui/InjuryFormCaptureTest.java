package com.tribunaltrack.desktop.ui;

import com.tribunaltrack.desktop.api.forms.dto.FormCaptureContext;
import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class InjuryFormCaptureTest {
    private static FormCaptureContext context(String status, List<String> submitted) {
        return new FormCaptureContext("INJURY", Map.of("caseStatus", status), List.of(), List.of(), List.of(), List.of(), submitted);
    }
    @Test void onlyOffersUnsubmittedPrerequisiteReadyFormsForRole() {
        assertEquals(List.of("I"), InjuryFormCapture.available(FormEligibility.submittableFormNumbers("IO"), context("REGISTERED", List.of())));
        assertTrue(InjuryFormCapture.available(FormEligibility.submittableFormNumbers("OWNER"), context("REGISTERED", List.of())).isEmpty());
        assertEquals(List.of("III"), InjuryFormCapture.available(FormEligibility.submittableFormNumbers("OWNER"), context("RIGHTS_DELIVERED", List.of("I", "II"))));
        assertEquals(List.of("IV"), InjuryFormCapture.available(FormEligibility.submittableFormNumbers("OWNER"), context("RIGHTS_DELIVERED", List.of("I", "II", "III"))));
    }
    @Test void claimantWaitsForIarAndInsurerWaitsForTribunalReview() {
        assertTrue(InjuryFormCapture.available(FormEligibility.submittableFormNumbers("CLAIMANT"), context("RIGHTS_DELIVERED", List.of("I"))).isEmpty());
        assertEquals(List.of("VI"), InjuryFormCapture.available(FormEligibility.submittableFormNumbers("CLAIMANT"), context("IAR_FILED", List.of("I", "V"))));
        assertTrue(InjuryFormCapture.available(List.of("XI"), context("DAR_FILED", List.of("VII"))).isEmpty());
        assertEquals(List.of("XI"), InjuryFormCapture.available(List.of("XI"), context("TRIBUNAL_REVIEW", List.of("VII"))));
    }
    @Test void requiresSourceDocumentAndTypedClaimantScope() {
        var fields = InjuryFormCapture.fields("VI", context("IAR_FILED", List.of("I", "V")));
        assertTrue(fields.stream().anyMatch(f -> f.key().equals("claimantPersonId") && f.required() && f.kind() == CaptureDialog.Kind.CHOICE));
        assertTrue(fields.stream().anyMatch(f -> f.key().equals("evidenceDocumentId") && f.required()));
        assertTrue(fields.stream().anyMatch(f -> f.key().equals("medicalExpenses") && f.kind() == CaptureDialog.Kind.MONEY));
        assertFalse(InjuryFormCapture.SUPPORTED.contains("XVI"));
    }
}
