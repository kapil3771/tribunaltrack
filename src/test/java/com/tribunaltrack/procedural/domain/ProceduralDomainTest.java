package com.tribunaltrack.procedural.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.tribunaltrack.procedural.domain.model.Hearing;
import com.tribunaltrack.procedural.domain.model.Notice;
import com.tribunaltrack.procedural.domain.model.ReasonedOrder;
import com.tribunaltrack.procedural.domain.vo.HearingPurpose;
import com.tribunaltrack.procedural.domain.vo.HearingStatus;
import com.tribunaltrack.procedural.domain.vo.NoticeStatus;
import com.tribunaltrack.procedural.domain.vo.NoticeType;
import com.tribunaltrack.procedural.domain.vo.OrderStatus;
import com.tribunaltrack.procedural.domain.vo.OrderType;
import com.tribunaltrack.procedural.domain.vo.ServiceMethod;
import com.tribunaltrack.shared.exception.ValidationException;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class ProceduralDomainTest {

    private static final LocalDate D = LocalDate.of(2026, 4, 1);

    @Test
    void hearingLifecycleRequiresReasonToAdjournAndDateToHold() {
        Hearing hearing = Hearing.schedule(1L, HearingPurpose.EVIDENCE, D, "11:00", "Room 1", 100L);
        assertEquals(HearingStatus.SCHEDULED, hearing.status());

        assertThrows(ValidationException.class, () -> hearing.adjourn("  ", null, 100L));

        hearing.recordHeld(D, "evidence taken", 100L);
        assertEquals(HearingStatus.HELD, hearing.status());
        assertEquals(D, hearing.heldOn());
        // Terminal: no further changes.
        assertThrows(ValidationException.class, () -> hearing.cancel("late", 100L));
    }

    @Test
    void noticeServiceRequiresIssueThenProof() {
        Notice notice = Notice.draft(1L, null, null, NoticeType.HEARING_NOTICE, "Insurer",
                ServiceMethod.REGISTERED_POST, null, 100L);
        assertEquals(NoticeStatus.DRAFT, notice.status());

        // Service cannot be recorded before issue.
        assertThrows(ValidationException.class, () -> notice.markServed(D, "RPAD-1", 100L));

        notice.issue(D, null, 100L);
        assertEquals(NoticeStatus.ISSUED, notice.status());
        assertThrows(ValidationException.class, () -> notice.markServed(D, "  ", 100L));

        notice.markServed(D, "RPAD-1", 100L);
        assertEquals(NoticeStatus.SERVED, notice.status());
        assertThrows(ValidationException.class, () -> notice.markFailed("again", 100L));
    }

    @Test
    void orderMustBePronouncedBeforeCertifiedCopy() {
        ReasonedOrder order = ReasonedOrder.draft(1L, null, OrderType.INTERIM, "ORD-1", "Interim",
                D, "The insurer shall deposit.", 100L);
        assertEquals(OrderStatus.DRAFT, order.status());

        assertThrows(ValidationException.class, () -> order.attachCertifiedCopy(9L, 100L));
        assertThrows(ValidationException.class, () -> order.pronounce(null, "PO", 100L));

        order.pronounce(D, "Presiding Officer", 100L);
        assertEquals(OrderStatus.PRONOUNCED, order.status());
        order.attachCertifiedCopy(9L, 100L);
        assertEquals(OrderStatus.CERTIFIED_COPY_ISSUED, order.status());
        assertEquals(9L, order.certifiedCopyDocumentId());
    }

    @Test
    void reasonedTextIsMandatory() {
        assertThrows(ValidationException.class, () -> ReasonedOrder.draft(1L, null, OrderType.OTHER,
                null, "Title", D, "   ", 100L));
    }

    @Test
    void noticeAddresseeAndTypeAreMandatory() {
        assertThrows(ValidationException.class, () -> Notice.draft(1L, null, null, null, "x",
                ServiceMethod.POST, null, 100L));
        assertThrows(ValidationException.class, () -> Notice.draft(1L, null, null,
                NoticeType.OTHER, "  ", ServiceMethod.POST, null, 100L));
    }

    @Test
    void terminalHearingStatesCannotBeRescheduled() {
        Hearing hearing = Hearing.schedule(1L, HearingPurpose.ARGUMENTS, D, null, null, 100L);
        hearing.cancel("settled", 100L);
        assertEquals(HearingStatus.CANCELLED, hearing.status());
        assertThrows(ValidationException.class, () -> hearing.reschedule(D.plusDays(1), null, null, 100L));
    }
}
