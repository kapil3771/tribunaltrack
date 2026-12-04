package com.tribunaltrack.postaward.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record CompleteObligationRequest(
        @NotNull LocalDate completedAt,
        @NotBlank @Size(max = 500) String evidenceReference,
        @NotBlank @Size(max = 1000) String outcome) {
}
