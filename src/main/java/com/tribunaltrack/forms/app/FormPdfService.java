package com.tribunaltrack.forms.app;

import com.tribunaltrack.forms.app.port.FormPdfRenderer;
import com.tribunaltrack.forms.domain.model.FormFieldProjection;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FormPdfService {
    private final FormSubmissionService submissions;
    private final FormProjectionService projections;
    private final FormPdfRenderer renderer;

    public FormPdfService(FormSubmissionService submissions, FormProjectionService projections,
            FormPdfRenderer renderer) {
        this.submissions = submissions;
        this.projections = projections;
        this.renderer = renderer;
    }

    @Transactional(readOnly = true)
    public byte[] render(Long submissionId) {
        var submission = submissions.get(submissionId);
        List<String> lines = new ArrayList<>();
        for (FormFieldProjection field : projections.fields(submissionId)) {
            lines.add(field.fieldPath() + ": " + (field.valueText() == null ? "" : field.valueText()));
        }
        return renderer.render(submission, lines);
    }
}
