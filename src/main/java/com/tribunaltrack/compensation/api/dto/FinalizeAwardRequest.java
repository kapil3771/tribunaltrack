package com.tribunaltrack.compensation.api.dto;
import jakarta.validation.constraints.*; import java.math.BigDecimal; import java.time.LocalDate;
public record FinalizeAwardRequest(@NotNull LocalDate awardDate,@NotNull @DecimalMin("0.00") @Digits(integer=17,fraction=2) BigDecimal interestAmount,@NotNull @Min(1) Integer expectedDraftRevision,@NotNull Long reviewId){}
