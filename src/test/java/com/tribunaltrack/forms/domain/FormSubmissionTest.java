package com.tribunaltrack.forms.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.tribunaltrack.forms.domain.model.FormSubmission;
import com.tribunaltrack.forms.domain.vo.FormNumber;
import com.tribunaltrack.shared.exception.FormLockedException;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class FormSubmissionTest {
    @Test
    void submissionIsImmediatelyLocked() {
        FormSubmission form = FormSubmission.submit(1L, FormNumber.I, "{}", 7L, Instant.EPOCH);
        assertEquals(Instant.EPOCH, form.lock().lockedAt());
        assertThrows(FormLockedException.class, form::rejectMutation);
    }

    @Test
    void formSevenDeclaresStatutoryPrerequisites() {
        assertEquals(8, FormNumber.VII.requiredForms().size());
    }
}
