package com.tribunaltrack.postaward.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record SubmitObligationRequest(
        @NotNull LocalDate submittedAt,
        @NotBlank @Size(max = 500) String evidenceReference) {
}
