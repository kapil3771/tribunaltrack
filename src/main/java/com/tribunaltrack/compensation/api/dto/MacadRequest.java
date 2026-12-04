package com.tribunaltrack.compensation.api.dto;
import jakarta.validation.constraints.*; import java.math.BigDecimal;
public record MacadRequest(@NotNull @DecimalMin("0.00") BigDecimal protectedAmount,@NotBlank String instrument){}
