package com.tribunaltrack.forms.app;

import com.tribunaltrack.forms.app.port.FormPdfRenderer;
import com.tribunaltrack.forms.domain.model.FormFieldProjection;
import com.tribunaltrack.forms.domain.model.FormSubmission;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FormPdfService {
    private final FormSubmissionService submissions;
    private final FormProjectionService projections;
    private final FormPdfRenderer renderer;
    private final FormCopyService copies;

    public FormPdfService(FormSubmissionService submissions, FormProjectionService projections,
            FormPdfRenderer renderer, FormCopyService copies) {
        this.submissions = submissions;
        this.projections = projections;
        this.renderer = renderer;
        this.copies = copies;
    }

    @Transactional(readOnly = true)
    public byte[] render(Long submissionId) {
        return renderAuthorized(submissions.get(submissionId));
    }

    /** The named copy recipient may render just this copy, without general form access. */
    @Transactional(readOnly = true)
    public byte[] renderCopy(Long copyId) {
        return renderAuthorized(copies.authorizeCopyDownload(copyId));
    }

    private byte[] renderAuthorized(FormSubmission submission) {
        List<String> lines = new ArrayList<>();
        for (FormFieldProjection field : projections.fields(submission.id())) {
            lines.add(field.fieldPath() + ": " + (field.valueText() == null ? "" : field.valueText()));
        }
        return renderer.render(submission, lines);
    }
}
