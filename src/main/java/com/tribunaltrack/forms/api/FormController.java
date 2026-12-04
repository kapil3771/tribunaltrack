package com.tribunaltrack.forms.api;

import com.tribunaltrack.forms.api.dto.FormResponse;
import com.tribunaltrack.forms.api.dto.SubmitFormRequest;
import com.tribunaltrack.forms.app.FormPdfService;
import com.tribunaltrack.forms.app.FormSubmissionService;
import com.tribunaltrack.forms.app.FormCaptureService;
import com.tribunaltrack.forms.domain.vo.FormNumber;
import com.tribunaltrack.identity.app.port.AuthenticatedPrincipal;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class FormController {
    private final FormSubmissionService submissions;
    private final FormPdfService pdfs;
    private final FormCaptureService capture;

    public FormController(FormSubmissionService submissions, FormPdfService pdfs, FormCaptureService capture) {
        this.submissions = submissions;
        this.pdfs = pdfs;
        this.capture = capture;
    }

    @GetMapping("/cases/{caseId}/forms/capture-context")
    @PreAuthorize("hasAuthority('FORM_READ')")
    public FormCaptureService.Context captureContext(@PathVariable Long caseId) { return capture.context(caseId); }

    @GetMapping("/forms/{submissionId}/content")
    @PreAuthorize("hasAuthority('FORM_READ')")
    public java.util.Map<String, Object> content(@PathVariable Long submissionId) { return submissions.content(submissionId); }

    @GetMapping("/cases/{caseId}/forms")
    @PreAuthorize("hasAuthority('FORM_READ')")
    public List<FormResponse> list(@PathVariable Long caseId) {
        return submissions.list(caseId).stream().map(FormResponse::from).toList();
    }

    @PostMapping("/cases/{caseId}/forms/{formNumber}")
    @PreAuthorize("hasAuthority('FORM_SUBMIT')")
    public ResponseEntity<FormResponse> submit(@PathVariable Long caseId,
            @PathVariable String formNumber, @Valid @RequestBody SubmitFormRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        var saved = submissions.submit(caseId, FormNumber.from(formNumber),
                request.payload(), principal.userId(), request.insurancePolicyId());
        return ResponseEntity.created(URI.create("/api/v1/forms/" + saved.id()))
                .body(FormResponse.from(saved));
    }

    @GetMapping("/forms/{submissionId}")
    @PreAuthorize("hasAuthority('FORM_READ')")
    public FormResponse get(@PathVariable Long submissionId) {
        return FormResponse.from(submissions.get(submissionId));
    }

    @GetMapping("/forms/{submissionId}/pdf")
    @PreAuthorize("hasAuthority('FORM_PDF_READ')")
    public ResponseEntity<byte[]> pdf(@PathVariable Long submissionId) {
        var submission = submissions.get(submissionId);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentDisposition(ContentDisposition.attachment()
                .filename("form-" + submission.formNumber() + "-" + submission.id() + ".pdf")
                .build());
        return ResponseEntity.ok().headers(headers).contentType(MediaType.APPLICATION_PDF)
                .body(pdfs.render(submissionId));
    }
}
