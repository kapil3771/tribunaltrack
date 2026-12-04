package com.tribunaltrack.workflow.domain.model;

import com.tribunaltrack.workflow.domain.vo.DelayStatus;
import com.tribunaltrack.workflow.domain.vo.MilestoneType;
import java.time.Instant;
import java.util.Objects;

public record ComplianceLog(Long id, Long caseId, MilestoneType milestone, String detail,
        DelayStatus delayStatus, Instant recordedAt) {
    public ComplianceLog {
        Objects.requireNonNull(caseId); Objects.requireNonNull(milestone);
        Objects.requireNonNull(detail); Objects.requireNonNull(delayStatus);
        recordedAt = recordedAt == null ? Instant.now() : recordedAt;
    }
    public static ComplianceLog record(Long caseId, MilestoneType milestone, String detail,
            DelayStatus delayStatus) {
        return new ComplianceLog(null, caseId, milestone, detail, delayStatus, Instant.now());
    }
}
