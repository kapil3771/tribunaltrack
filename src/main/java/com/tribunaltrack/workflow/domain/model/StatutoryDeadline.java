package com.tribunaltrack.workflow.domain.model;

import com.tribunaltrack.shared.exception.ValidationException;
import com.tribunaltrack.workflow.domain.vo.DeadlineBasis;
import com.tribunaltrack.workflow.domain.vo.DelayStatus;
import com.tribunaltrack.workflow.domain.vo.MilestoneType;
import java.time.LocalDate;
import java.util.Objects;

public final class StatutoryDeadline {
    private final Long id;
    private final Long caseId;
    private final MilestoneType milestone;
    private final DeadlineBasis basis;
    private final String legalReference;
    private final LocalDate originalDueDate;
    private LocalDate dueDate;
    private LocalDate actualDate;
    private DelayStatus delayStatus;

    private StatutoryDeadline(Long id, Long caseId, MilestoneType milestone, DeadlineBasis basis,
            String legalReference, LocalDate originalDueDate, LocalDate dueDate,
            LocalDate actualDate, DelayStatus delayStatus) {
        this.id = id;
        this.caseId = Objects.requireNonNull(caseId);
        this.milestone = Objects.requireNonNull(milestone);
        this.basis = Objects.requireNonNull(basis);
        this.legalReference = Objects.requireNonNull(legalReference);
        this.originalDueDate = Objects.requireNonNull(originalDueDate);
        this.dueDate = Objects.requireNonNull(dueDate);
        this.actualDate = actualDate;
        this.delayStatus = Objects.requireNonNull(delayStatus);
    }

    public static StatutoryDeadline create(Long caseId, MilestoneType milestone,
            DeadlineBasis basis, String legalReference, LocalDate dueDate) {
        if (caseId == null || dueDate == null) throw new ValidationException("Deadline case and due date are required");
        return new StatutoryDeadline(null, caseId, milestone, basis, legalReference,
                dueDate, dueDate, null, DelayStatus.PENDING);
    }

    public static StatutoryDeadline rehydrate(Long id, Long caseId, MilestoneType milestone,
            DeadlineBasis basis, String legalReference, LocalDate originalDueDate,
            LocalDate dueDate, LocalDate actualDate, DelayStatus delayStatus) {
        return new StatutoryDeadline(id, caseId, milestone, basis, legalReference,
                originalDueDate, dueDate, actualDate, delayStatus);
    }

    public void complete(LocalDate date) {
        if (actualDate != null) return;
        actualDate = Objects.requireNonNull(date);
        delayStatus = date.isAfter(dueDate) ? DelayStatus.DELAYED : DelayStatus.ON_TIME;
    }

    public void extendTo(LocalDate revisedDate) {
        if (actualDate != null) throw new ValidationException("A completed deadline cannot be extended");
        if (revisedDate == null || !revisedDate.isAfter(dueDate))
            throw new ValidationException("Revised deadline must be after the current due date");
        dueDate = revisedDate;
    }

    public Long id() { return id; }
    public Long caseId() { return caseId; }
    public MilestoneType milestone() { return milestone; }
    public DeadlineBasis basis() { return basis; }
    public String legalReference() { return legalReference; }
    public LocalDate originalDueDate() { return originalDueDate; }
    public LocalDate dueDate() { return dueDate; }
    public LocalDate actualDate() { return actualDate; }
    public DelayStatus delayStatus() { return delayStatus; }
}
