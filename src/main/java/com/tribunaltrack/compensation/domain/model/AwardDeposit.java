package com.tribunaltrack.compensation.domain.model;
import com.tribunaltrack.compensation.domain.vo.DepositStatus; import com.tribunaltrack.shared.exception.ValidationException; import com.tribunaltrack.shared.vo.Money; import java.time.LocalDate;
public record AwardDeposit(Long id,Long awardId,Money amount,LocalDate depositedAt,DepositStatus status,Long recordedBy) { public AwardDeposit {if(awardId==null||amount==null||amount.isNegative())throw new ValidationException("Valid award deposit is required");} }
