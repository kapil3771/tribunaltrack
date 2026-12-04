package com.tribunaltrack.appeal.api;

import com.tribunaltrack.appeal.api.dto.AppealDtos.AppealResponse;
import com.tribunaltrack.appeal.api.dto.AppealDtos.DisposeAppealRequest;
import com.tribunaltrack.appeal.api.dto.AppealDtos.FileAppealRequest;
import com.tribunaltrack.appeal.api.dto.AppealDtos.GrantStayRequest;
import com.tribunaltrack.appeal.api.dto.AppealDtos.LiftStayRequest;
import com.tribunaltrack.appeal.api.dto.AppealDtos.ModifyStayRequest;
import com.tribunaltrack.appeal.api.dto.AppealDtos.RemandAppealRequest;
import com.tribunaltrack.appeal.api.dto.AppealDtos.WithdrawAppealRequest;
import com.tribunaltrack.appeal.app.AppealService;
import com.tribunaltrack.identity.app.port.AuthenticatedPrincipal;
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

/** Appeal and stay lifecycle endpoints (APL-001). */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Appeal & Stay", description = "Record appeals against awards and their stay lifecycle")
public class AppealController {

    private final AppealService appeals;

    public AppealController(AppealService appeals) {
        this.appeals = appeals;
    }

    @PostMapping("/cases/{caseId}/appeals")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('APPEAL_MANAGE')")
    @Operation(summary = "File an appeal against a case/award")
    public AppealResponse file(
            @PathVariable Long caseId,
            @Valid @RequestBody FileAppealRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return AppealResponse.from(appeals.file(
                caseId, request.awardId(), request.forum(), request.appealNumber(), request.filedOn(),
                request.appellant(), request.respondent(), actor(principal)));
    }

    @GetMapping("/cases/{caseId}/appeals")
    @PreAuthorize("hasAuthority('APPEAL_READ')")
    @Operation(summary = "List appeals for a case")
    public List<AppealResponse> listByCase(@PathVariable Long caseId) {
        return appeals.listByCase(caseId).stream().map(AppealResponse::from).toList();
    }

    @GetMapping("/appeals/{appealId}")
    @PreAuthorize("hasAuthority('APPEAL_READ')")
    @Operation(summary = "Get an appeal")
    public AppealResponse get(@PathVariable Long appealId) {
        return AppealResponse.from(appeals.get(appealId));
    }

    @PatchMapping("/appeals/{appealId}/admit")
    @PreAuthorize("hasAuthority('APPEAL_MANAGE')")
    @Operation(summary = "Admit a filed appeal")
    public AppealResponse admit(
            @PathVariable Long appealId, @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return AppealResponse.from(appeals.admit(appealId, actor(principal)));
    }

    @PatchMapping("/appeals/{appealId}/stay")
    @PreAuthorize("hasAuthority('APPEAL_MANAGE')")
    @Operation(summary = "Grant a stay", description = "An order reference is mandatory.")
    public AppealResponse grantStay(
            @PathVariable Long appealId,
            @Valid @RequestBody GrantStayRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return AppealResponse.from(appeals.grantStay(
                appealId, request.grantedOn(), request.orderReference(), actor(principal)));
    }

    @PatchMapping("/appeals/{appealId}/stay/modify")
    @PreAuthorize("hasAuthority('APPEAL_MANAGE')")
    @Operation(summary = "Record a modification of the stay in force")
    public AppealResponse modifyStay(
            @PathVariable Long appealId,
            @Valid @RequestBody ModifyStayRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return AppealResponse.from(appeals.modifyStay(appealId, request.note(), actor(principal)));
    }

    @PatchMapping("/appeals/{appealId}/stay/lift")
    @PreAuthorize("hasAuthority('APPEAL_MANAGE')")
    @Operation(summary = "Lift the stay in force")
    public AppealResponse liftStay(
            @PathVariable Long appealId,
            @Valid @RequestBody LiftStayRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return AppealResponse.from(appeals.liftStay(appealId, request.liftedOn(), actor(principal)));
    }

    @PatchMapping("/appeals/{appealId}/dispose")
    @PreAuthorize("hasAuthority('APPEAL_MANAGE')")
    @Operation(summary = "Dispose of an appeal with its outcome")
    public AppealResponse dispose(
            @PathVariable Long appealId,
            @Valid @RequestBody DisposeAppealRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return AppealResponse.from(appeals.dispose(
                appealId, request.disposalDate(), request.outcome(), actor(principal)));
    }

    @PatchMapping("/appeals/{appealId}/remand")
    @PreAuthorize("hasAuthority('APPEAL_MANAGE')")
    @Operation(summary = "Record a remand with its order reference")
    public AppealResponse remand(
            @PathVariable Long appealId,
            @Valid @RequestBody RemandAppealRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return AppealResponse.from(appeals.remand(
                appealId, request.disposalDate(), request.remandOrderReference(), actor(principal)));
    }

    @PatchMapping("/appeals/{appealId}/withdraw")
    @PreAuthorize("hasAuthority('APPEAL_MANAGE')")
    @Operation(summary = "Withdraw an appeal with a reason")
    public AppealResponse withdraw(
            @PathVariable Long appealId,
            @Valid @RequestBody WithdrawAppealRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return AppealResponse.from(appeals.withdraw(appealId, request.reason(), actor(principal)));
    }

    private static Long actor(AuthenticatedPrincipal principal) {
        return principal == null ? null : principal.userId();
    }
}
