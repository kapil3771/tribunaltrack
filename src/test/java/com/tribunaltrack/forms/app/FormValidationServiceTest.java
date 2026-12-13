package com.tribunaltrack.forms.app;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.tribunaltrack.forms.domain.model.FormSubmission;
import com.tribunaltrack.forms.domain.repository.FormSubmissionRepository;
import com.tribunaltrack.forms.domain.vo.FormNumber;
import com.tribunaltrack.shared.exception.ValidationException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class FormValidationServiceTest {
    @Test
    void formOneHasNoPrerequisite() {
        var service = new FormValidationService(new MemoryRepository());
        assertDoesNotThrow(() -> service.validate(1L, FormNumber.I, Map.of("firNumber", "1")));
    }

    @Test
    void formFiveRequiresFormsOneThreeAndFour() {
        var service = new FormValidationService(new MemoryRepository());
        assertThrows(ValidationException.class,
                () -> service.validate(1L, FormNumber.V, Map.of("report", "IAR")));
    }

    private static final class MemoryRepository implements FormSubmissionRepository {
        private final List<FormSubmission> values = new ArrayList<>();
        public FormSubmission save(FormSubmission value) { values.add(value); return value; }
        public Optional<FormSubmission> findById(Long id) { return Optional.empty(); }
        public Optional<FormSubmission> findByCaseIdAndFormNumber(Long caseId, FormNumber number) { return Optional.empty(); }
        public List<FormSubmission> findByCaseId(Long caseId) { return List.of(); }
        public boolean existsByCaseIdAndFormNumber(Long caseId, FormNumber number) { return false; }
    }
}
