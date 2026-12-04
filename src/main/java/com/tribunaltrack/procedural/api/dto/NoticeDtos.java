package com.tribunaltrack.procedural.api.dto;

import com.tribunaltrack.procedural.domain.model.Notice;
import com.tribunaltrack.procedural.domain.vo.NoticeStatus;
import com.tribunaltrack.procedural.domain.vo.NoticeType;
import com.tribunaltrack.procedural.domain.vo.ServiceMethod;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/** Request/response payloads for the notice endpoints (PROC-001). */
public final class NoticeDtos {

    private NoticeDtos() {
    }

    public record CreateNoticeRequest(
            Long hearingId,
            Long orderId,
            @NotNull NoticeType noticeType,
            @NotBlank @Size(max = 300) String addressee,
            @NotNull ServiceMethod serviceMethod,
            @Size(max = 1000) String remarks) {
    }

    public record IssueNoticeRequest(
            @NotNull LocalDate issuedDate,
            @Size(max = 1000) String remarks) {
    }

    public record ServeNoticeRequest(
            @NotNull LocalDate servedDate,
            @NotBlank @Size(max = 500) String proofReference) {
    }

    public record AcknowledgeNoticeRequest(
            @NotNull LocalDate acknowledgementDate,
            @NotBlank @Size(max = 500) String acknowledgementReference) {
    }

    public record FailureRequest(
            @NotBlank @Size(max = 500) String reason) {
    }

    public record NoticeResponse(
            Long id,
            Long caseId,
            Long hearingId,
            Long orderId,
            NoticeType noticeType,
            String addressee,
            ServiceMethod serviceMethod,
            NoticeStatus status,
            LocalDate issuedDate,
            LocalDate servedDate,
            LocalDate acknowledgementDate,
            String proofReference,
            String acknowledgementReference,
            String failureReason,
            String remarks) {

        public static NoticeResponse from(Notice notice) {
            return new NoticeResponse(notice.id(), notice.caseId(), notice.hearingId(),
                    notice.orderId(), notice.noticeType(), notice.addressee(), notice.serviceMethod(),
                    notice.status(), notice.issuedDate(), notice.servedDate(),
                    notice.acknowledgementDate(), notice.proofReference(),
                    notice.acknowledgementReference(), notice.failureReason(), notice.remarks());
        }
    }
}
