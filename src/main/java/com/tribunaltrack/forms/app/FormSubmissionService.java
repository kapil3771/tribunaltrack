package com.tribunaltrack.forms.app;

import com.tribunaltrack.caseregistry.domain.repository.CaseRepository;
import com.tribunaltrack.forms.domain.event.FormSubmittedEvent;
import com.tribunaltrack.forms.domain.model.FormSubmission;
import com.tribunaltrack.forms.domain.repository.FormSubmissionRepository;
import com.tribunaltrack.forms.domain.vo.FormNumber;
import com.tribunaltrack.shared.exception.FormLockedException;
import com.tribunaltrack.shared.exception.ResourceNotFoundException;
import com.tribunaltrack.shared.exception.ValidationException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;
import com.tribunaltrack.workflow.api.SubmissionGateApi;
import org.springframework.beans.factory.annotation.Autowired;

@Service
public class FormSubmissionService {
    private final CaseRepository cases;
    private final FormSubmissionRepository submissions;
    private final FormValidationService validation;
    private final FormProjectionService projection;
    private final ObjectMapper objectMapper;
    private final ApplicationEventPublisher events;
    private final SubmissionGateApi workflowGate;

    @Autowired
    public FormSubmissionService(CaseRepository cases, FormSubmissionRepository submissions,
            FormValidationService validation, FormProjectionService projection,
            ObjectMapper objectMapper, ApplicationEventPublisher events, SubmissionGateApi workflowGate) {
        this.cases = cases;
        this.submissions = submissions;
        this.validation = validation;
        this.projection = projection;
        this.objectMapper = objectMapper;
        this.events = events;
        this.workflowGate = workflowGate;
    }

    public FormSubmissionService(CaseRepository cases, FormSubmissionRepository submissions,
            FormValidationService validation, FormProjectionService projection,
            ObjectMapper objectMapper, ApplicationEventPublisher events) {
        this(cases, submissions, validation, projection, objectMapper, events, (caseId, number) -> { });
    }

    @Transactional
    public FormSubmission submit(Long caseId, FormNumber number, Map<String, Object> payload,
            Long submittedBy) {
        requireCase(caseId);
        workflowGate.validate(caseId, number);
        if (submissions.existsByCaseIdAndFormNumber(caseId, number)) {
            throw new FormLockedException("Form " + number + " has already been submitted for case " + caseId);
        }
        validation.validate(caseId, number, payload);
        FormSubmission saved = submissions.save(FormSubmission.submit(
                caseId, number, serialize(payload), submittedBy, Instant.now()));
        projection.project(saved.id(), payload);
        events.publishEvent(new FormSubmittedEvent(saved.id(), caseId, number));
        return saved;
    }

    @Transactional(readOnly = true)
    public FormSubmission get(Long submissionId) {
        return submissions.findById(submissionId)
                .orElseThrow(() -> ResourceNotFoundException.of("FormSubmission", submissionId));
    }

    @Transactional(readOnly = true)
    public List<FormSubmission> list(Long caseId) {
        requireCase(caseId);
        return submissions.findByCaseId(caseId);
    }

    private void requireCase(Long caseId) {
        if (cases.findById(caseId).isEmpty()) throw ResourceNotFoundException.of("Case", caseId);
    }

    private String serialize(Map<String, Object> payload) {
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (Exception exception) {
            throw new ValidationException("Form payload could not be serialized");
        }
    }
}
