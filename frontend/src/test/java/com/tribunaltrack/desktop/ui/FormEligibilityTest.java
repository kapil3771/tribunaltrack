package com.tribunaltrack.desktop.ui;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The submit dialog must offer only the forms the backend's statutory submitter policy will
 * accept. Mirrors {@code forms.app.FormSubmitterPolicy} and excludes Form XIX for every role.
 */
class FormEligibilityTest {

    @Test
    void ioOnlySeesInvestigationForms() {
        List<String> forms = FormEligibility.submittableFormNumbers("IO");

        assertEquals(List.of("I", "II", "V", "VII", "VIII", "IX", "X", "XX"), forms);
        assertFalse(forms.contains("III"), "Form III is the driver/owner's form, not the IO's");
        assertFalse(forms.contains("IV"), "Form IV is the owner's form, not the IO's");
        assertFalse(forms.contains("XI"), "Form XI belongs to the insurer");
    }

    @Test
    void ownerSeesDriverAndOwnerFormsOnly() {
        assertEquals(List.of("III", "IV"), FormEligibility.submittableFormNumbers("OWNER"));
    }

    @Test
    void claimantSeesVictimFormsOnly() {
        assertEquals(List.of("VI", "VIA"), FormEligibility.submittableFormNumbers("CLAIMANT"));
    }

    @Test
    void insurerSeesInsuranceAndWrittenSubmissions() {
        assertEquals(List.of("XI", "XIII", "XIV"),
                FormEligibility.submittableFormNumbers("INSURANCE_OFFICER"));
    }

    @Test
    void slsaRepSeesVictimImpactReport() {
        assertEquals(List.of("XII"), FormEligibility.submittableFormNumbers("SLSA_REP"));
    }

    @Test
    void tribunalClerkSeesComputationComplianceAndMactInformation() {
        assertEquals(List.of("XIII", "XIV", "XV", "XVI", "XVII", "XVIII", "XX"),
                FormEligibility.submittableFormNumbers("TRIBUNAL_CLERK"));
    }

    @Test
    void formXixIsNeverOffered() {
        for (String role : List.of("IO", "TRIBUNAL_CLERK", "INSURANCE_OFFICER", "SLSA_REP",
                "OWNER", "CLAIMANT", "ADMIN")) {
            assertFalse(FormEligibility.submittableFormNumbers(role).contains("XIX"),
                    role + " must never be offered Form XIX");
            assertFalse(FormEligibility.canSubmit(role, "XIX"));
        }
    }

    @Test
    void adminHasNoStatutorySubmitterRights() {
        assertTrue(FormEligibility.submittableFormNumbers("ADMIN").isEmpty());
    }

    @Test
    void unknownOrMissingRoleFailsClosed() {
        assertTrue(FormEligibility.submittableFormNumbers(null).isEmpty());
        assertTrue(FormEligibility.submittableFormNumbers("").isEmpty());
        assertTrue(FormEligibility.submittableFormNumbers("NOPE").isEmpty());
        assertFalse(FormEligibility.canSubmit(null, "I"));
    }

    @Test
    void roleMatchingIsCaseInsensitive() {
        assertEquals(FormEligibility.submittableFormNumbers("IO"),
                FormEligibility.submittableFormNumbers("io"));
        assertTrue(FormEligibility.canSubmit("owner", "III"));
    }
}
