package com.tribunaltrack.compensation.api.dto;
import com.tribunaltrack.compensation.domain.vo.CompensationHead; import jakarta.validation.constraints.NotNull; import java.math.BigDecimal; import java.util.Map;
public record InjuryCompensationRequest(@NotNull Map<CompensationHead,BigDecimal> heads){}
