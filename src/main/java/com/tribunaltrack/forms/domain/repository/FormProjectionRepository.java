package com.tribunaltrack.forms.domain.repository;

import com.tribunaltrack.forms.domain.model.FormFieldProjection;
import java.util.List;

public interface FormProjectionRepository {
    void replaceForSubmission(Long submissionId, List<FormFieldProjection> fields);
    List<FormFieldProjection> findBySubmissionId(Long submissionId);
}
