package com.tribunaltrack.appeal.api.dto;

import com.tribunaltrack.appeal.domain.model.Appeal;
import com.tribunaltrack.appeal.domain.vo.AppealStatus;
import com.tribunaltrack.appeal.domain.vo.AppellateForum;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/** Request/response payloads for the appeal endpoints (APL-001). */
public final class AppealDtos {

    private AppealDtos() {
    }

    public record FileAppealRequest(
            Long awardId,
            @NotNull AppellateForum forum,
            @NotBlank @Size(max = 120) String appealNumber,
            @NotNull LocalDate filedOn,
            @NotBlank @Size(max = 300) String appellant,
            @Size(max = 300) String respondent) {
    }

    public record GrantStayRequest(
            @NotNull LocalDate grantedOn,
            @NotBlank @Size(max = 500) String orderReference) {
    }

    public record ModifyStayRequest(
            @NotBlank @Size(max = 1000) String note) {
    }

    public record LiftStayRequest(
            @NotNull LocalDate liftedOn) {
    }

    public record DisposeAppealRequest(
            @NotNull LocalDate disposalDate,
            @NotBlank @Size(max = 2000) String outcome) {
    }

    public record RemandAppealRequest(
            @NotNull LocalDate disposalDate,
            @NotBlank @Size(max = 500) String remandOrderReference) {
    }

    public record WithdrawAppealRequest(
            @NotBlank @Size(max = 2000) String reason) {
    }

    public record AppealResponse(
            Long id,
            Long caseId,
            Long awardId,
            AppellateForum forum,
            String appealNumber,
            LocalDate filedOn,
            String appellant,
            String respondent,
            AppealStatus status,
            boolean stayActive,
            LocalDate stayGrantedOn,
            LocalDate stayLiftedOn,
            String stayOrderReference,
            String stayModificationNote,
            LocalDate disposalDate,
            String disposalOutcome,
            String remandOrderReference) {

        public static AppealResponse from(Appeal appeal) {
            return new AppealResponse(appeal.id(), appeal.caseId(), appeal.awardId(), appeal.forum(),
                    appeal.appealNumber(), appeal.filedOn(), appeal.appellant(), appeal.respondent(),
                    appeal.status(), appeal.stayActive(), appeal.stayGrantedOn(),
                    appeal.stayLiftedOn(), appeal.stayOrderReference(), appeal.stayModificationNote(),
                    appeal.disposalDate(), appeal.disposalOutcome(), appeal.remandOrderReference());
        }
    }
}
