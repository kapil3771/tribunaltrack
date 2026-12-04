package com.tribunaltrack.procedural.api;

import com.tribunaltrack.identity.app.port.AuthenticatedPrincipal;
import com.tribunaltrack.procedural.api.dto.NoticeDtos.AcknowledgeNoticeRequest;
import com.tribunaltrack.procedural.api.dto.NoticeDtos.CreateNoticeRequest;
import com.tribunaltrack.procedural.api.dto.NoticeDtos.FailureRequest;
import com.tribunaltrack.procedural.api.dto.NoticeDtos.IssueNoticeRequest;
import com.tribunaltrack.procedural.api.dto.NoticeDtos.NoticeResponse;
import com.tribunaltrack.procedural.api.dto.NoticeDtos.ServeNoticeRequest;
import com.tribunaltrack.procedural.app.NoticeService;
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

/** Notice creation and service-of-process endpoints (PROC-001). */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Procedural — Notices", description = "Issue notices and record service of process")
public class NoticeController {

    private final NoticeService notices;

    public NoticeController(NoticeService notices) {
        this.notices = notices;
    }

    @PostMapping("/cases/{caseId}/notices")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('NOTICE_MANAGE')")
    @Operation(summary = "Create a draft notice")
    public NoticeResponse create(
            @PathVariable Long caseId,
            @Valid @RequestBody CreateNoticeRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return NoticeResponse.from(notices.create(
                caseId, request.hearingId(), request.orderId(), request.noticeType(),
                request.addressee(), request.serviceMethod(), request.remarks(), actor(principal)));
    }

    @GetMapping("/cases/{caseId}/notices")
    @PreAuthorize("hasAuthority('NOTICE_READ')")
    @Operation(summary = "List notices for a case")
    public List<NoticeResponse> listByCase(@PathVariable Long caseId) {
        return notices.listByCase(caseId).stream().map(NoticeResponse::from).toList();
    }

    @GetMapping("/notices/{noticeId}")
    @PreAuthorize("hasAuthority('NOTICE_READ')")
    @Operation(summary = "Get a notice")
    public NoticeResponse get(@PathVariable Long noticeId) {
        return NoticeResponse.from(notices.get(noticeId));
    }

    @PatchMapping("/notices/{noticeId}/issue")
    @PreAuthorize("hasAuthority('NOTICE_MANAGE')")
    @Operation(summary = "Issue a draft notice")
    public NoticeResponse issue(
            @PathVariable Long noticeId,
            @Valid @RequestBody IssueNoticeRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return NoticeResponse.from(notices.issue(
                noticeId, request.issuedDate(), request.remarks(), actor(principal)));
    }

    @PatchMapping("/notices/{noticeId}/serve")
    @PreAuthorize("hasAuthority('NOTICE_MANAGE')")
    @Operation(summary = "Record service of a notice",
            description = "Requires an explicit service date and proof reference.")
    public NoticeResponse serve(
            @PathVariable Long noticeId,
            @Valid @RequestBody ServeNoticeRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return NoticeResponse.from(notices.serve(
                noticeId, request.servedDate(), request.proofReference(), actor(principal)));
    }

    @PatchMapping("/notices/{noticeId}/acknowledge")
    @PreAuthorize("hasAuthority('NOTICE_MANAGE')")
    @Operation(summary = "Record acknowledgement of a notice")
    public NoticeResponse acknowledge(
            @PathVariable Long noticeId,
            @Valid @RequestBody AcknowledgeNoticeRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return NoticeResponse.from(notices.acknowledge(
                noticeId, request.acknowledgementDate(), request.acknowledgementReference(),
                actor(principal)));
    }

    @PatchMapping("/notices/{noticeId}/fail")
    @PreAuthorize("hasAuthority('NOTICE_MANAGE')")
    @Operation(summary = "Record a failed service", description = "A failure reason is mandatory.")
    public NoticeResponse fail(
            @PathVariable Long noticeId,
            @Valid @RequestBody FailureRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return NoticeResponse.from(notices.fail(noticeId, request.reason(), actor(principal)));
    }

    @PatchMapping("/notices/{noticeId}/return-unserved")
    @PreAuthorize("hasAuthority('NOTICE_MANAGE')")
    @Operation(summary = "Record a notice returned unserved")
    public NoticeResponse returnUnserved(
            @PathVariable Long noticeId,
            @Valid @RequestBody FailureRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return NoticeResponse.from(notices.returnUnserved(
                noticeId, request.reason(), actor(principal)));
    }

    private static Long actor(AuthenticatedPrincipal principal) {
        return principal == null ? null : principal.userId();
    }
}
