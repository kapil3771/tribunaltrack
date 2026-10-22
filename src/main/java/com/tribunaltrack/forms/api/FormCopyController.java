package com.tribunaltrack.forms.api;

import com.tribunaltrack.forms.api.dto.CreateFormCopyRequest;
import com.tribunaltrack.forms.api.dto.FormCopyResponse;
import com.tribunaltrack.forms.app.FormCopyService;
import com.tribunaltrack.forms.app.FormPdfService;
import com.tribunaltrack.forms.domain.vo.CopyRecipientKind;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Statutory form copy endpoints. Routing requires {@code FORM_COPY_MANAGE};
 * reading requires {@code FORM_COPY_READ} and is further scoped in the service
 * (case reader sees the submission's copies; a recipient sees only their own).
 */
@RestController
@RequestMapping("/api/v1")
public class FormCopyController {

    private final FormCopyService copies;
    private final FormPdfService pdfs;

    public FormCopyController(FormCopyService copies, FormPdfService pdfs) {
        this.copies = copies;
        this.pdfs = pdfs;
    }

    @PostMapping("/forms/{submissionId}/copies")
    @PreAuthorize("hasAuthority('FORM_COPY_MANAGE')")
    public ResponseEntity<FormCopyResponse> route(@PathVariable Long submissionId,
            @Valid @RequestBody CreateFormCopyRequest request) {
        var saved = copies.route(submissionId, CopyRecipientKind.from(request.recipientKind()),
                request.recipientUserId(), request.recipientLabel());
        return ResponseEntity.created(URI.create("/api/v1/copies/" + saved.id()))
                .body(FormCopyResponse.from(saved));
    }

    @GetMapping("/forms/{submissionId}/copies")
    @PreAuthorize("hasAuthority('FORM_COPY_READ')")
    public List<FormCopyResponse> listForSubmission(@PathVariable Long submissionId) {
        return copies.listForSubmission(submissionId).stream().map(FormCopyResponse::from).toList();
    }

    @GetMapping("/copies/me")
    @PreAuthorize("hasAuthority('FORM_COPY_READ')")
    public List<FormCopyResponse> myCopies() {
        return copies.listForRecipient().stream().map(FormCopyResponse::from).toList();
    }

    @PatchMapping("/copies/{copyId}/acknowledge")
    @PreAuthorize("hasAuthority('FORM_COPY_READ')")
    public FormCopyResponse acknowledge(@PathVariable Long copyId) {
        return FormCopyResponse.from(copies.acknowledge(copyId));
    }

    /**
     * The rendered form behind a specific copy. Authorized for the named
     * recipient only — it never widens general form or case access.
     */
    @org.springframework.web.bind.annotation.GetMapping("/copies/{copyId}/pdf")
    @PreAuthorize("hasAuthority('FORM_COPY_READ') and hasAuthority('FORM_PDF_READ')")
    public ResponseEntity<byte[]> pdf(@PathVariable Long copyId) {
        var submission = copies.authorizeCopyDownload(copyId);
        return ResponseEntity.ok()
                .header("Content-Disposition", "attachment; filename=\"form-"
                        + submission.formNumber() + "-" + submission.id() + ".pdf\"")
                .contentType(org.springframework.http.MediaType.APPLICATION_PDF)
                .body(pdfs.renderCopy(copyId));
    }
}
