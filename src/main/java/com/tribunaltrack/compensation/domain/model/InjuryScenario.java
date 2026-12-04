package com.tribunaltrack.compensation.domain.model;

import com.tribunaltrack.compensation.domain.vo.CompensationHead;
import java.math.BigDecimal;
import java.util.List;

/** Immutable input basis attached to an existing compensation computation, not a calculation engine. */
public record InjuryScenario(String name, int revision, Long previousComputationId,
        String methodNote, List<Input> inputs) {
    public enum Basis { EVIDENCE_LINKED, ASSUMPTION, MISSING_EVIDENCE }
    public record Input(CompensationHead head, BigDecimal amount, Basis basis, String explanation,
            Long documentId, Integer versionNumber, String contentHash) {}
    public InjuryScenario { inputs = List.copyOf(inputs); }
}
