package com.tribunaltrack.workflow.domain.model;

import com.tribunaltrack.shared.exception.ValidationException;
import com.tribunaltrack.workflow.domain.vo.ExtensionStatus;
import com.tribunaltrack.workflow.domain.vo.MilestoneType;
import java.time.Instant;
import java.time.LocalDate;

public final class ExtensionRequest {
    private final Long id; private final Long caseId; private final Long deadlineId;
    private final MilestoneType milestone; private final LocalDate requestedDate;
    private final String justification; private final Long requestedBy; private final Instant requestedAt;
    private ExtensionStatus status; private String decisionReason; private Long decidedBy; private Instant decidedAt;

    private ExtensionRequest(Long id, Long caseId, Long deadlineId, MilestoneType milestone,
            LocalDate requestedDate, String justification, Long requestedBy, Instant requestedAt,
            ExtensionStatus status, String decisionReason, Long decidedBy, Instant decidedAt) {
        this.id=id; this.caseId=caseId; this.deadlineId=deadlineId; this.milestone=milestone;
        this.requestedDate=requestedDate; this.justification=justification; this.requestedBy=requestedBy;
        this.requestedAt=requestedAt; this.status=status; this.decisionReason=decisionReason;
        this.decidedBy=decidedBy; this.decidedAt=decidedAt;
    }
    public static ExtensionRequest request(Long caseId, Long deadlineId, MilestoneType milestone,
            LocalDate date, String justification, Long requestedBy) {
        if (milestone != MilestoneType.IAR && milestone != MilestoneType.DAR)
            throw new ValidationException("Only IAR and DAR deadlines may be extended");
        if (justification == null || justification.isBlank())
            throw new ValidationException("Reasons beyond the investigating officer's control are required");
        return new ExtensionRequest(null, caseId, deadlineId, milestone, date, justification.trim(),
                requestedBy, Instant.now(), ExtensionStatus.PENDING, null, null, null);
    }
    public static ExtensionRequest rehydrate(Long id, Long caseId, Long deadlineId, MilestoneType milestone,
            LocalDate date, String justification, Long requestedBy, Instant requestedAt,
            ExtensionStatus status, String decisionReason, Long decidedBy, Instant decidedAt) {
        return new ExtensionRequest(id,caseId,deadlineId,milestone,date,justification,requestedBy,
                requestedAt,status,decisionReason,decidedBy,decidedAt);
    }
    public void decide(boolean approved, String reason, Long userId) {
        if (status != ExtensionStatus.PENDING) throw new ValidationException("Extension request is already decided");
        if (reason == null || reason.isBlank()) throw new ValidationException("Tribunal decision reason is required");
        status=approved?ExtensionStatus.APPROVED:ExtensionStatus.REFUSED; decisionReason=reason.trim();
        decidedBy=userId; decidedAt=Instant.now();
    }
    public Long id(){return id;} public Long caseId(){return caseId;} public Long deadlineId(){return deadlineId;}
    public MilestoneType milestone(){return milestone;} public LocalDate requestedDate(){return requestedDate;}
    public String justification(){return justification;} public Long requestedBy(){return requestedBy;}
    public Instant requestedAt(){return requestedAt;} public ExtensionStatus status(){return status;}
    public String decisionReason(){return decisionReason;} public Long decidedBy(){return decidedBy;}
    public Instant decidedAt(){return decidedAt;}
}
