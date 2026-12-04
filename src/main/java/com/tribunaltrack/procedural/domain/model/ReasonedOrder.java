package com.tribunaltrack.procedural.domain.model;

import static com.tribunaltrack.procedural.domain.model.ProceduralValidation.bound;
import static com.tribunaltrack.procedural.domain.model.ProceduralValidation.optional;
import static com.tribunaltrack.procedural.domain.model.ProceduralValidation.requireDate;
import static com.tribunaltrack.procedural.domain.model.ProceduralValidation.requireText;

import com.tribunaltrack.procedural.domain.vo.OrderStatus;
import com.tribunaltrack.procedural.domain.vo.OrderType;
import com.tribunaltrack.shared.exception.ValidationException;
import java.time.Instant;
import java.time.LocalDate;

/**
 * A reasoned order (PROC-004). DRAFT → PRONOUNCED → CERTIFIED_COPY_ISSUED.
 * A pronounced order records when and by whom it was pronounced; a certified
 * copy links to a stored document. The reasoned text is mandatory and immutable
 * once the order is recorded (amendments create a new order of type OTHER or a
 * fresh draft, preserving the register's integrity).
 */
public final class ReasonedOrder {

    private static final int NUMBER_MAX = 120;
    private static final int TITLE_MAX = 300;
    private static final int BY_MAX = 200;
    private static final int TEXT_MAX = 8000;

    private final Long id;
    private final Long caseId;
    private final Long hearingId;
    private final OrderType orderType;
    private final String orderNumber;
    private final String title;
    private final LocalDate orderDate;
    private final String reasonedText;
    private final Long recordedBy;
    private final Instant createdAt;

    private OrderStatus status;
    private LocalDate pronouncedDate;
    private String pronouncedBy;
    private Long certifiedCopyDocumentId;
    private Long lastUpdatedBy;

    private ReasonedOrder(
            Long id, Long caseId, Long hearingId, OrderType orderType, String orderNumber,
            String title, LocalDate orderDate, String reasonedText, OrderStatus status,
            LocalDate pronouncedDate, String pronouncedBy, Long certifiedCopyDocumentId,
            Long recordedBy, Long lastUpdatedBy, Instant createdAt) {
        if (caseId == null) {
            throw new ValidationException("An order must belong to a case");
        }
        if (orderType == null) {
            throw new ValidationException("An order type is required");
        }
        this.id = id;
        this.caseId = caseId;
        this.hearingId = hearingId;
        this.orderType = orderType;
        this.orderNumber = optional(orderNumber, NUMBER_MAX, "Order number");
        this.title = requireText(title, "Title", TITLE_MAX);
        this.orderDate = requireDate(orderDate, "Order date");
        this.reasonedText = requireText(reasonedText, "Reasoned text", TEXT_MAX);
        this.status = status == null ? OrderStatus.DRAFT : status;
        this.pronouncedDate = pronouncedDate;
        this.pronouncedBy = optional(pronouncedBy, BY_MAX, "Pronounced by");
        this.certifiedCopyDocumentId = certifiedCopyDocumentId;
        this.recordedBy = recordedBy;
        this.lastUpdatedBy = lastUpdatedBy;
        this.createdAt = createdAt == null ? Instant.now() : createdAt;
    }

    public static ReasonedOrder draft(
            Long caseId, Long hearingId, OrderType orderType, String orderNumber, String title,
            LocalDate orderDate, String reasonedText, Long actor) {
        return new ReasonedOrder(null, caseId, hearingId, orderType, orderNumber, title, orderDate,
                reasonedText, OrderStatus.DRAFT, null, null, null, actor, actor, Instant.now());
    }

    public static ReasonedOrder rehydrate(
            Long id, Long caseId, Long hearingId, OrderType orderType, String orderNumber,
            String title, LocalDate orderDate, String reasonedText, OrderStatus status,
            LocalDate pronouncedDate, String pronouncedBy, Long certifiedCopyDocumentId,
            Long recordedBy, Long lastUpdatedBy, Instant createdAt) {
        return new ReasonedOrder(id, caseId, hearingId, orderType, orderNumber, title, orderDate,
                reasonedText, status, pronouncedDate, pronouncedBy, certifiedCopyDocumentId,
                recordedBy, lastUpdatedBy, createdAt);
    }

    public void pronounce(LocalDate pronouncedDate, String pronouncedBy, Long actor) {
        if (status != OrderStatus.DRAFT) {
            throw new ValidationException("Only a draft order can be pronounced");
        }
        LocalDate date = requireDate(pronouncedDate, "Pronounced date");
        String by = requireText(pronouncedBy, "Pronounced by", BY_MAX);
        this.status = OrderStatus.PRONOUNCED;
        this.pronouncedDate = date;
        this.pronouncedBy = by;
        this.lastUpdatedBy = actor;
    }

    public void attachCertifiedCopy(Long documentId, Long actor) {
        if (status == OrderStatus.DRAFT) {
            throw new ValidationException("An order must be pronounced before a certified copy is issued");
        }
        if (documentId == null) {
            throw new ValidationException("A certified-copy document id is required");
        }
        this.certifiedCopyDocumentId = documentId;
        this.status = OrderStatus.CERTIFIED_COPY_ISSUED;
        this.lastUpdatedBy = actor;
    }

    public Long id() {
        return id;
    }

    public Long caseId() {
        return caseId;
    }

    public Long hearingId() {
        return hearingId;
    }

    public OrderType orderType() {
        return orderType;
    }

    public String orderNumber() {
        return orderNumber;
    }

    public String title() {
        return title;
    }

    public LocalDate orderDate() {
        return orderDate;
    }

    public String reasonedText() {
        return reasonedText;
    }

    public OrderStatus status() {
        return status;
    }

    public LocalDate pronouncedDate() {
        return pronouncedDate;
    }

    public String pronouncedBy() {
        return pronouncedBy;
    }

    public Long certifiedCopyDocumentId() {
        return certifiedCopyDocumentId;
    }

    public Long recordedBy() {
        return recordedBy;
    }

    public Long lastUpdatedBy() {
        return lastUpdatedBy;
    }

    public Instant createdAt() {
        return createdAt;
    }
}
