package com.tribunaltrack.retention.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PlaceLegalHoldRequest(
        @NotBlank @Size(max = 60) String subjectType,
        @NotBlank @Size(max = 120) String subjectId,
        @NotBlank @Size(max = 500) String reason) {
}
