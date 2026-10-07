package com.tribunaltrack.procedural.api.dto;

import com.tribunaltrack.procedural.domain.model.Hearing;
import com.tribunaltrack.procedural.domain.vo.HearingPurpose;
import com.tribunaltrack.procedural.domain.vo.HearingStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/** Request/response payloads for the hearing endpoints (PROC-002). */
public final class HearingDtos {

    private HearingDtos() {
    }

    public record ScheduleHearingRequest(
            @NotNull HearingPurpose purpose,
            @NotNull LocalDate scheduledDate,
            @Size(max = 10) String scheduledTime,
            @Size(max = 200) String location) {
    }

    public record RescheduleHearingRequest(
            @NotNull LocalDate scheduledDate,
            @Size(max = 10) String scheduledTime,
            @Size(max = 200) String location) {
    }

    public record RecordHearingRequest(
            @NotNull LocalDate heldOn,
            @Size(max = 2000) String outcomeNotes) {
    }

    public record AdjournHearingRequest(
            @NotBlank @Size(max = 1000) String reason,
            LocalDate nextHearingDate) {
    }

    public record HearingResponse(
            Long id,
            Long caseId,
            HearingPurpose purpose,
            HearingStatus status,
            LocalDate scheduledDate,
            String scheduledTime,
            String location,
            String outcomeNotes,
            LocalDate heldOn,
            String adjournmentReason,
            LocalDate nextHearingDate) {

        public static HearingResponse from(Hearing hearing) {
            return new HearingResponse(hearing.id(), hearing.caseId(), hearing.purpose(),
                    hearing.status(), hearing.scheduledDate(), hearing.scheduledTime(),
                    hearing.location(), hearing.outcomeNotes(), hearing.heldOn(),
                    hearing.adjournmentReason(), hearing.nextHearingDate());
        }
    }
}
