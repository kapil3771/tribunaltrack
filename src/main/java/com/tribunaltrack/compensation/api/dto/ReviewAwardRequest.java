package com.tribunaltrack.compensation.api.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;

public record ReviewAwardRequest(@NotNull @Min(1) Integer expectedDraftRevision,
        @NotBlank @Pattern(regexp="APPROVE|CHANGES_REQUESTED") String decision,
        @NotBlank @Size(max=16000) String reviewNote,
        @NotBlank @Size(max=16000) String assumptionsDecision,
        @DecimalMin("0.00") @Digits(integer=17,fraction=2) BigDecimal interestAmount,
        @Size(max=8000) String interestExplanation, Long orderDocumentId, Integer orderVersionNumber) {}
