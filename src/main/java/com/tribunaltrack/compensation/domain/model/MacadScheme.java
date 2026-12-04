package com.tribunaltrack.compensation.domain.model;
import com.tribunaltrack.shared.exception.ValidationException; import com.tribunaltrack.shared.vo.Money;
public record MacadScheme(Long id,Long awardId,Money protectedAmount,String instrument,Long configuredBy){public MacadScheme{if(awardId==null||protectedAmount==null||protectedAmount.isNegative()||instrument==null||instrument.isBlank())throw new ValidationException("Valid MACAD scheme is required");}}
