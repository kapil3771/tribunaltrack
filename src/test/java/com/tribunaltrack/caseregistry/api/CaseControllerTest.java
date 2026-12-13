package com.tribunaltrack.caseregistry.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.tribunaltrack.caseregistry.api.dto.CaseResponse;
import com.tribunaltrack.caseregistry.api.dto.PatchCaseRequest;
import com.tribunaltrack.caseregistry.app.CaseRegistrationService;
import com.tribunaltrack.caseregistry.app.InsuranceService;
import com.tribunaltrack.caseregistry.app.StakeholderService;
import com.tribunaltrack.caseregistry.app.VehicleService;
import com.tribunaltrack.caseregistry.domain.model.Case;
import com.tribunaltrack.caseregistry.domain.vo.CaseStatus;
import com.tribunaltrack.caseregistry.domain.vo.FirIdentifier;
import com.tribunaltrack.shared.exception.ValidationException;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

/** Regression tests for TT-CRIT-001 on the Case Registry PATCH boundary. */
class CaseControllerTest {

    private final CaseRegistrationService caseRegistrationService =
            mock(CaseRegistrationService.class);
    private final CaseController controller = new CaseController(
            caseRegistrationService,
            mock(StakeholderService.class),
            mock(VehicleService.class),
            mock(InsuranceService.class));

    @Test
    void patchWithStatusIsRejected() {
        ValidationException ex = assertThrows(
                ValidationException.class,
                () -> controller.patch(1L, new PatchCaseRequest("REGISTERED")));

        assertTrue(
                ex.getMessage().contains("workflow transition"),
                "rejection must direct callers to the workflow transition endpoint");
        verifyNoInteractions(caseRegistrationService);
    }

    @Test
    void patchWithoutStatusReturnsCurrentCase() {
        Case existing = Case.rehydrate(
                1L,
                FirIdentifier.of("100/2024", LocalDate.of(2024, 1, 10), "City PS", "279 IPC"),
                LocalDate.of(2024, 1, 5),
                null,
                "NH48 Km 23",
                null,
                CaseStatus.REGISTERED);
        when(caseRegistrationService.getCase(1L)).thenReturn(existing);

        CaseResponse response = controller.patch(1L, new PatchCaseRequest(null));

        assertEquals(1L, response.id());
        assertEquals("100/2024", response.firNumber());
        assertEquals("REGISTERED", response.status());
        verify(caseRegistrationService).getCase(1L);
    }
}
