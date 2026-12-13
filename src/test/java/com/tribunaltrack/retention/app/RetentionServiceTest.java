package com.tribunaltrack.retention.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.tribunaltrack.audit.app.AuditService;
import com.tribunaltrack.retention.app.port.RetentionExecutionPort;
import com.tribunaltrack.retention.domain.LegalHold;
import com.tribunaltrack.retention.domain.RetentionCategory;
import com.tribunaltrack.shared.exception.ResourceNotFoundException;
import com.tribunaltrack.shared.exception.ValidationException;
import com.tribunaltrack.support.InMemoryLegalHoldRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class RetentionServiceTest {

    private static final Instant NOW = Instant.parse("2026-10-08T00:00:00Z");

    private InMemoryLegalHoldRepository holds;
    private RetentionExecutionPort execution;
    private RetentionService service;

    private RetentionService serviceWith(RetentionProperties properties) {
        holds = new InMemoryLegalHoldRepository();
        execution = mock(RetentionExecutionPort.class);
        return new RetentionService(holds, new RetentionPolicyEngine(properties), execution, mock(AuditService.class),
                properties);
    }

    @BeforeEach
    void setUp() {
        service = serviceWith(new RetentionProperties());
    }

    @Test
    void disabledPolicyNeverDelegatesToExecution() {
        RetentionDecision decision = service.apply("CASE_RECORD", "42", NOW);
        assertFalse(decision.actionable());
        verify(execution, never()).archive(any(), any(), any());
    }

    @Test
    void enabledPolicyArchivesWhenNoHoldIsActive() {
        RetentionProperties properties = new RetentionProperties();
        properties.setEnabled(true);
        properties.setCategories(Map.of("CASE_RECORD", Duration.ofDays(3650)));
        RetentionService enabled = serviceWith(properties);

        RetentionDecision decision = enabled.apply("CASE_RECORD", "42", NOW);
        assertTrue(decision.actionable());
        verify(execution).archive(RetentionCategory.CASE_RECORD, "42", NOW.minus(Duration.ofDays(3650)));
    }

    @Test
    void activeLegalHoldBlocksArchival() {
        RetentionProperties properties = new RetentionProperties();
        properties.setEnabled(true);
        properties.setCategories(Map.of("CASE_RECORD", Duration.ofDays(3650)));
        RetentionService enabled = serviceWith(properties);
        holds.save(LegalHold.place("CASE_RECORD", "42", "pending appeal", 1L, NOW));

        RetentionDecision decision = enabled.apply("CASE_RECORD", "42", NOW);
        assertFalse(decision.actionable());
        verify(execution, never()).archive(any(), any(), any());
    }

    @Test
    void releasingAHoldReenablesArchival() {
        RetentionProperties properties = new RetentionProperties();
        properties.setEnabled(true);
        properties.setCategories(Map.of("CASE_RECORD", Duration.ofDays(3650)));
        RetentionService enabled = serviceWith(properties);
        LegalHold hold = enabled.placeHold("CASE_RECORD", "42", "pending appeal", 1L);

        enabled.releaseHold(hold.id(), "appeal decided", 1L);

        assertTrue(enabled.apply("CASE_RECORD", "42", NOW).actionable());
        verify(execution).archive(RetentionCategory.CASE_RECORD, "42", NOW.minus(Duration.ofDays(3650)));
    }

    @Test
    void rejectsUnknownCategoryAndMissingHold() {
        assertThrows(ValidationException.class, () -> service.apply("NOT_A_CATEGORY", "42", NOW));
        assertThrows(ResourceNotFoundException.class, () -> service.releaseHold(999L, "reason", 1L));
    }

    @Test
    void policyViewReportsDisabledStateAndNotice() {
        RetentionPolicyView view = service.policy();
        assertFalse(view.executionEnabled());
        assertTrue(view.notice().contains("approved policy"));
    }
}
