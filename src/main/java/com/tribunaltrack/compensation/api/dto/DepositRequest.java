package com.tribunaltrack.compensation.api.dto;
import jakarta.validation.constraints.*; import java.math.BigDecimal; import java.time.LocalDate;
public record DepositRequest(@NotNull @DecimalMin("0.00") BigDecimal amount,@NotNull LocalDate depositedAt){}
