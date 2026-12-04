package com.tribunaltrack.compensation.api.dto;
import jakarta.validation.constraints.*; import java.math.BigDecimal;
public record AllocationRequest(@NotNull Long claimantPersonId,@NotNull @DecimalMin("0.00") BigDecimal releasedAmount,@NotNull @DecimalMin("0.00") BigDecimal protectedAmount){}
