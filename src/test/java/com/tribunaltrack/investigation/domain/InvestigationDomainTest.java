package com.tribunaltrack.investigation.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.tribunaltrack.investigation.domain.model.AccidentDetail;
import com.tribunaltrack.investigation.domain.model.Hospital;
import com.tribunaltrack.investigation.domain.model.MechanicalInspection;
import com.tribunaltrack.investigation.domain.model.TreatmentRecord;
import com.tribunaltrack.investigation.domain.model.VerificationReport;
import com.tribunaltrack.shared.exception.ValidationException;
import org.junit.jupiter.api.Test;

class InvestigationDomainTest {

    @Test
    void accidentDetailsRequireCase() {
        assertThrows(ValidationException.class, () -> AccidentDetail.record(
                null, null, null, null, null, null, null, null, null, null, null, null, null));
    }

    @Test
    void hospitalRequiresName() {
        assertThrows(ValidationException.class, () -> Hospital.record(
                " ", null, null, null, null, null, null, null, null, null, null, null));
    }

    @Test
    void mechanicalInspectionRequiresVehicle() {
        assertThrows(ValidationException.class, () -> MechanicalInspection.record(
                1L, null, null, null, null, null, null, null, null, null, null, null,
                null, null, null, null, null));
    }

    @Test
    void treatmentRequiresPerson() {
        assertThrows(ValidationException.class, () -> TreatmentRecord.record(
                1L, null, null, null, null, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null, null));
    }

    @Test
    void verificationRetainsDarFinding() {
        VerificationReport report = VerificationReport.record(
                1L, 2L, true, "report attached", false, null, false, null, "Paid Driver",
                false, null, false, null, null, null, false, null, null, true,
                "authority report", true, null, false, "Simple", "minor injury");
        assertEquals("authority report", report.permitFitnessRemarks());
        assertEquals("Simple", report.injuryNature());
    }
}
