package com.tribunaltrack.forms.domain.repository;

import com.tribunaltrack.forms.domain.model.FormCopy;
import java.util.List;
import java.util.Optional;

/** Repository port for statutory form copies. */
public interface FormCopyRepository {

    FormCopy save(FormCopy copy);

    Optional<FormCopy> findById(Long id);

    List<FormCopy> findByFormSubmissionId(Long formSubmissionId);

    List<FormCopy> findByCaseId(Long caseId);

    /** Copies addressed to a specific internal user (across all cases). */
    List<FormCopy> findByRecipientUserId(Long recipientUserId);
}
