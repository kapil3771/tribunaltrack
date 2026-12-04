package com.tribunaltrack.procedural.api;

import com.tribunaltrack.identity.app.port.AuthenticatedPrincipal;
import com.tribunaltrack.procedural.api.dto.HearingDtos.AdjournHearingRequest;
import com.tribunaltrack.procedural.api.dto.HearingDtos.HearingResponse;
import com.tribunaltrack.procedural.api.dto.HearingDtos.RecordHearingRequest;
import com.tribunaltrack.procedural.api.dto.HearingDtos.RescheduleHearingRequest;
import com.tribunaltrack.procedural.api.dto.HearingDtos.ScheduleHearingRequest;
import com.tribunaltrack.procedural.app.HearingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Hearing scheduling and adjudication endpoints (PROC-002). */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Procedural — Hearings", description = "Schedule hearings, record outcomes and adjournments")
public class HearingController {

    private final HearingService hearings;

    public HearingController(HearingService hearings) {
        this.hearings = hearings;
    }

    @PostMapping("/cases/{caseId}/hearings")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('HEARING_MANAGE')")
    @Operation(summary = "Schedule a hearing", description = "Case-scoped; requires HEARING_MANAGE.")
    public HearingResponse schedule(
            @PathVariable Long caseId,
            @Valid @RequestBody ScheduleHearingRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return HearingResponse.from(hearings.schedule(
                caseId, request.purpose(), request.scheduledDate(), request.scheduledTime(),
                request.location(), actor(principal)));
    }

    @GetMapping("/cases/{caseId}/hearings")
    @PreAuthorize("hasAuthority('HEARING_READ')")
    @Operation(summary = "List hearings for a case")
    public List<HearingResponse> listByCase(@PathVariable Long caseId) {
        return hearings.listByCase(caseId).stream().map(HearingResponse::from).toList();
    }

    @GetMapping("/hearings/{hearingId}")
    @PreAuthorize("hasAuthority('HEARING_READ')")
    @Operation(summary = "Get a hearing")
    public HearingResponse get(@PathVariable Long hearingId) {
        return HearingResponse.from(hearings.get(hearingId));
    }

    @PatchMapping("/hearings/{hearingId}/reschedule")
    @PreAuthorize("hasAuthority('HEARING_MANAGE')")
    @Operation(summary = "Reschedule a scheduled hearing")
    public HearingResponse reschedule(
            @PathVariable Long hearingId,
            @Valid @RequestBody RescheduleHearingRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return HearingResponse.from(hearings.reschedule(
                hearingId, request.scheduledDate(), request.scheduledTime(), request.location(),
                actor(principal)));
    }

    @PatchMapping("/hearings/{hearingId}/held")
    @PreAuthorize("hasAuthority('HEARING_MANAGE')")
    @Operation(summary = "Record a hearing as held, with outcome notes")
    public HearingResponse recordHeld(
            @PathVariable Long hearingId,
            @Valid @RequestBody RecordHearingRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return HearingResponse.from(hearings.recordHeld(
                hearingId, request.heldOn(), request.outcomeNotes(), actor(principal)));
    }

    @PatchMapping("/hearings/{hearingId}/adjourn")
    @PreAuthorize("hasAuthority('HEARING_MANAGE')")
    @Operation(summary = "Adjourn a hearing", description = "A reason is mandatory.")
    public HearingResponse adjourn(
            @PathVariable Long hearingId,
            @Valid @RequestBody AdjournHearingRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return HearingResponse.from(hearings.adjourn(
                hearingId, request.reason(), request.nextHearingDate(), actor(principal)));
    }

    @PatchMapping("/hearings/{hearingId}/cancel")
    @PreAuthorize("hasAuthority('HEARING_MANAGE')")
    @Operation(summary = "Cancel a scheduled hearing", description = "A reason is mandatory.")
    public HearingResponse cancel(
            @PathVariable Long hearingId,
            @Valid @RequestBody AdjournHearingRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return HearingResponse.from(hearings.cancel(hearingId, request.reason(), actor(principal)));
    }

    private static Long actor(AuthenticatedPrincipal principal) {
        return principal == null ? null : principal.userId();
    }
}
