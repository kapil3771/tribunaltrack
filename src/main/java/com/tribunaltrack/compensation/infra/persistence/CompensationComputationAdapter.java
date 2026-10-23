package com.tribunaltrack.compensation.infra.persistence;

import com.tribunaltrack.compensation.domain.model.*;
import com.tribunaltrack.compensation.domain.repository.CompensationComputationRepository;
import com.tribunaltrack.compensation.domain.vo.*;
import com.tribunaltrack.shared.exception.ValidationException;
import com.tribunaltrack.shared.vo.Money;
import java.math.BigDecimal;
import java.util.*;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.ObjectMapper;

@Repository
public class CompensationComputationAdapter implements CompensationComputationRepository {
    private final CompensationJpaRepository jpa;
    private final ObjectMapper mapper;
    public CompensationComputationAdapter(CompensationJpaRepository jpa, ObjectMapper mapper) {
        this.jpa = jpa; this.mapper = mapper;
    }
    public CompensationComputation save(CompensationComputation c) {
        var e = c.id() == null ? new CompensationJpaEntity() : jpa.findById(c.id()).orElseThrow();
        if (c.id() != null) {
            // Recorded inputs, amounts and timestamps never change. Only one-way finalization is allowed.
            var existing = domain(e);
            if (!existing.items().equals(c.items()) || !existing.total().equals(c.total())
                    || !Objects.equals(existing.scenario(), c.scenario())
                    || !existing.caseId().equals(c.caseId()) || !existing.victimPersonId().equals(c.victimPersonId())
                    || existing.caseType() != c.caseType() || !existing.calculatedAt().equals(c.calculatedAt())
                    || existing.finalized() && !c.finalized())
                throw new ValidationException("Recorded computation cannot be overwritten; save a new revision");
            e.finalized = c.finalized();
        } else {
            e.caseId = c.caseId(); e.victimPersonId = c.victimPersonId(); e.caseType = c.caseType().name();
            e.itemsJson = c.items().stream().map(i -> i.head().name()+"="+i.amount().amount())
                    .collect(java.util.stream.Collectors.joining(","));
            e.totalAmount = c.total().amount(); e.calculatedAt = c.calculatedAt(); e.finalized = c.finalized();
            if (c.scenario() != null) {
                e.scenarioName = c.scenario().name(); e.scenarioRevision = c.scenario().revision();
                e.previousComputationId = c.scenario().previousComputationId();
                e.inputBasisJson = mapper.writeValueAsString(c.scenario());
            }
        }
        return domain(jpa.save(e));
    }
    public Optional<CompensationComputation> findById(Long id) { return jpa.findById(id).map(this::domain); }
    /** Compatibility lookup now returns the latest historical computation rather than an ambiguous single row. */
    public Optional<CompensationComputation> findByCaseIdAndVictimPersonId(Long c,Long v) {
        return jpa.findFirstByCaseIdAndVictimPersonIdOrderByIdDesc(c,v).map(this::domain);
    }
    public List<CompensationComputation> findByCaseId(Long c) {
        return jpa.findByCaseId(c).stream().map(this::domain).sorted(Comparator.comparing(CompensationComputation::id)).toList();
    }
    private CompensationComputation domain(CompensationJpaEntity e) {
        var items = Arrays.stream(e.itemsJson.split(",")).filter(s -> !s.isBlank()).map(s -> {
            var p = s.split("=",2); return new CompensationLineItem(CompensationHead.valueOf(p[0]),Money.inr(new BigDecimal(p[1])));
        }).toList();
        InjuryScenario scenario = e.inputBasisJson == null ? null : mapper.readValue(e.inputBasisJson, InjuryScenario.class);
        return CompensationComputation.rehydrate(e.getId(),e.caseId,e.victimPersonId,
                CompensationCaseType.valueOf(e.caseType),items,Money.inr(e.totalAmount),e.calculatedAt,e.finalized,scenario);
    }
}
