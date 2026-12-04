package com.tribunaltrack.postaward.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CancelObligationRequest(@NotBlank @Size(max = 500) String reason) {
}
