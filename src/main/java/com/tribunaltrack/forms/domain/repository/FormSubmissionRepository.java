package com.tribunaltrack.forms.domain.repository;

import com.tribunaltrack.forms.domain.model.FormSubmission;
import com.tribunaltrack.forms.domain.vo.FormNumber;
import java.util.List;
import java.util.Optional;

public interface FormSubmissionRepository {
    FormSubmission save(FormSubmission submission);
    Optional<FormSubmission> findById(Long id);
    Optional<FormSubmission> findByCaseIdAndFormNumber(Long caseId, FormNumber formNumber);
    List<FormSubmission> findByCaseId(Long caseId);
    boolean existsByCaseIdAndFormNumber(Long caseId, FormNumber formNumber);
}
