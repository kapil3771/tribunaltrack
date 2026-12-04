package com.tribunaltrack.compensation.api.dto;

import com.tribunaltrack.compensation.domain.model.InjuryScenario.Basis;
import com.tribunaltrack.compensation.domain.vo.CompensationHead;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.List;

public record InjuryScenarioRequest(@NotBlank @Size(max=120) String name,
        @NotNull Long victimPersonId, Long previousComputationId,
        @NotBlank @Size(max=8000) String methodNote,
        @NotEmpty @Size(max=20) List<@Valid Input> inputs) {
    public record Input(@NotNull CompensationHead head,
            @NotNull @DecimalMin("0.00") @Digits(integer=17,fraction=2) BigDecimal amount,
            @NotNull Basis basis, @NotBlank @Size(max=8000) String explanation,
            Long documentId, Integer versionNumber) {}
}
