package com.tribunaltrack.appeal.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.tribunaltrack.appeal.domain.model.Appeal;
import com.tribunaltrack.appeal.domain.vo.AppealStatus;
import com.tribunaltrack.appeal.domain.vo.AppellateForum;
import com.tribunaltrack.shared.exception.ValidationException;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class AppealDomainTest {

    private static final LocalDate D = LocalDate.of(2026, 5, 1);

    private Appeal filed() {
        return Appeal.file(1L, null, AppellateForum.HIGH_COURT, "FA/1/2026", D, "Insurer",
                "Claimant", 100L);
    }

    @Test
    void stayLifecycleIsIndependentOfAppealStatus() {
        Appeal appeal = filed();
        appeal.admit(100L);
        assertEquals(AppealStatus.ADMITTED, appeal.status());
        assertFalse(appeal.stayActive());

        assertThrows(ValidationException.class, () -> appeal.grantStay(D, "  ", 100L));
        appeal.grantStay(D, "Stay order 1", 100L);
        assertTrue(appeal.stayActive());
        assertEquals(AppealStatus.ADMITTED, appeal.status());

        appeal.liftStay(D.plusMonths(1), 100L);
        assertFalse(appeal.stayActive());
        assertThrows(ValidationException.class, () -> appeal.liftStay(D, 100L));
    }

    @Test
    void disposeRequiresOutcomeAndIsTerminal() {
        Appeal appeal = filed();
        assertThrows(ValidationException.class, () -> appeal.dispose(D, "  ", 100L));
        appeal.dispose(D, "Appeal dismissed", 100L);
        assertEquals(AppealStatus.DISPOSED, appeal.status());
        assertThrows(ValidationException.class, () -> appeal.grantStay(D, "late", 100L));
    }

    @Test
    void remandRequiresOrderReference() {
        Appeal appeal = filed();
        assertThrows(ValidationException.class, () -> appeal.remand(D, "  ", 100L));
        appeal.remand(D, "Remand order 7", 100L);
        assertEquals(AppealStatus.REMANDED, appeal.status());
        assertEquals("Remand order 7", appeal.remandOrderReference());
    }

    @Test
    void activeStayIsClearedOnDisposal() {
        Appeal appeal = filed();
        appeal.admit(100L);
        appeal.grantStay(D, "Stay order 1", 100L);
        appeal.dispose(D.plusDays(10), "Dismissed", 100L);
        assertFalse(appeal.stayActive());
    }
}
