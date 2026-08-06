package com.tribunaltrack.compensation.api.dto;
import jakarta.validation.constraints.*; import java.math.BigDecimal; import java.time.LocalDate;
public record FinalizeAwardRequest(@NotNull LocalDate awardDate,@NotNull @DecimalMin("0.00") BigDecimal interestAmount){}
