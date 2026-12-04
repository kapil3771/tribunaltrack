package com.tribunaltrack.forms.app;

import com.tribunaltrack.forms.domain.repository.FormSubmissionRepository;
import com.tribunaltrack.forms.domain.vo.FormNumber;
import com.tribunaltrack.shared.exception.ValidationException;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Autowired;

/** Per-form structural validation and prerequisite dispatch. */
@Service
public class FormValidationService {
    private final FormSubmissionRepository submissions;
    private final FormCaptureService capture;

    public FormValidationService(FormSubmissionRepository submissions) {
        this(submissions, null);
    }

    @Autowired
    public FormValidationService(FormSubmissionRepository submissions, FormCaptureService capture) {
        this.submissions = submissions;
        this.capture = capture;
    }

    public void validate(Long caseId, FormNumber number, Map<String, Object> payload) {
        Map<String, String> errors = new LinkedHashMap<>();
        if (payload == null) {
            errors.put("payload", "must be a JSON object");
        } else if (payload.isEmpty() && number != FormNumber.XIX) {
            errors.put("payload", "must contain statutory form data");
        }
        if (!errors.isEmpty()) {
            throw new ValidationException("Form payload is invalid", errors);
        }
        if (payload.containsKey("captureVersion")) {
            if (capture == null) throw new IllegalStateException("Guided form validation is not configured");
            capture.validate(caseId, number, payload);
        }

        for (FormNumber required : number.requiredForms()) {
            if (!submissions.existsByCaseIdAndFormNumber(caseId, required)) {
                errors.put("dependency." + required, "Form " + required + " must be submitted first");
            }
        }
        if ((number == FormNumber.XVIII || number == FormNumber.XIX)
                && !hasEitherAwardSummary(caseId)) {
            errors.put("dependency.awardSummary", "Form XV or XVI must be submitted first");
        }
        if (!errors.isEmpty()) {
            throw new ValidationException("Form submission prerequisites are not satisfied", errors);
        }
    }

    private boolean hasEitherAwardSummary(Long caseId) {
        return submissions.existsByCaseIdAndFormNumber(caseId, FormNumber.XV)
                || submissions.existsByCaseIdAndFormNumber(caseId, FormNumber.XVI);
    }
}
