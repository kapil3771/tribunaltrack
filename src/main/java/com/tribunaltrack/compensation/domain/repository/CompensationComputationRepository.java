package com.tribunaltrack.compensation.domain.repository;
import com.tribunaltrack.compensation.domain.model.CompensationComputation; import java.util.*;
public interface CompensationComputationRepository {CompensationComputation save(CompensationComputation computation);Optional<CompensationComputation> findById(Long id);Optional<CompensationComputation> findByCaseIdAndVictimPersonId(Long caseId,Long victimId);List<CompensationComputation> findByCaseId(Long caseId);}
