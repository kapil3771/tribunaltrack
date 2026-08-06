package com.tribunaltrack.compensation.domain.model;
import com.tribunaltrack.shared.exception.ValidationException; import com.tribunaltrack.shared.vo.Money;
public record ClaimantAllocation(Long id,Long awardId,Long claimantPersonId,Money releasedAmount,Money protectedAmount){public ClaimantAllocation{if(awardId==null||claimantPersonId==null||releasedAmount==null||protectedAmount==null||releasedAmount.isNegative()||protectedAmount.isNegative())throw new ValidationException("Valid claimant allocation is required");}}
