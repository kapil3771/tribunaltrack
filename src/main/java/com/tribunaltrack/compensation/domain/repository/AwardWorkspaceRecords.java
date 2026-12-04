package com.tribunaltrack.compensation.domain.repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** Append-only supporting records for the existing award lifecycle. */
public interface AwardWorkspaceRecords {
    record Draft(Long id, Long awardId, int revision, Long computationId, String basis,
            BigDecimal principalAmount, String reasons, Long recordedBy, Instant recordedAt) {}
    record Review(Long id, Long awardId, int draftRevision, Long computationId, String decision,
            String reviewNote, String assumptionsDecision, BigDecimal interestAmount, String interestExplanation,
            Long orderDocumentId, Integer orderVersionNumber, String orderContentHash,
            Long reviewedBy, Instant reviewedAt) {}
    record DepositEntry(Long id, Long awardId, BigDecimal amount, LocalDate depositedOn,
            Long recordedBy, Instant recordedAt) {}
    void appendDraft(Draft draft);
    Review appendReview(Review review);
    List<Draft> drafts(Long awardId);
    List<Review> reviews(Long awardId);
    void appendDeposit(DepositEntry entry);
    List<DepositEntry> deposits(Long awardId);
}
