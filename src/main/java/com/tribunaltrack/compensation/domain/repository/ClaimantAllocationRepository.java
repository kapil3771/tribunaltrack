package com.tribunaltrack.compensation.domain.repository;
import com.tribunaltrack.compensation.domain.model.ClaimantAllocation; import java.util.List;
public interface ClaimantAllocationRepository {ClaimantAllocation save(ClaimantAllocation allocation);List<ClaimantAllocation> findByAwardId(Long awardId);}
