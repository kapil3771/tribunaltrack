package com.tribunaltrack.procedural.api.dto;

import com.tribunaltrack.procedural.domain.model.ReasonedOrder;
import com.tribunaltrack.procedural.domain.vo.OrderStatus;
import com.tribunaltrack.procedural.domain.vo.OrderType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/** Request/response payloads for the reasoned-order endpoints (PROC-004). */
public final class OrderDtos {

    private OrderDtos() {
    }

    public record DraftOrderRequest(
            Long hearingId,
            @NotNull OrderType orderType,
            @Size(max = 120) String orderNumber,
            @NotBlank @Size(max = 300) String title,
            @NotNull LocalDate orderDate,
            @NotBlank @Size(max = 8000) String reasonedText) {
    }

    public record PronounceOrderRequest(
            @NotNull LocalDate pronouncedDate,
            @NotBlank @Size(max = 200) String pronouncedBy) {
    }

    public record AttachCertifiedCopyRequest(
            @NotNull Long documentId) {
    }

    public record OrderResponse(
            Long id,
            Long caseId,
            Long hearingId,
            OrderType orderType,
            String orderNumber,
            String title,
            LocalDate orderDate,
            String reasonedText,
            OrderStatus status,
            LocalDate pronouncedDate,
            String pronouncedBy,
            Long certifiedCopyDocumentId) {

        public static OrderResponse from(ReasonedOrder order) {
            return new OrderResponse(order.id(), order.caseId(), order.hearingId(),
                    order.orderType(), order.orderNumber(), order.title(), order.orderDate(),
                    order.reasonedText(), order.status(), order.pronouncedDate(),
                    order.pronouncedBy(), order.certifiedCopyDocumentId());
        }
    }
}
