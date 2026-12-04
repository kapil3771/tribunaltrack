package com.tribunaltrack.retention.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ReleaseLegalHoldRequest(@NotBlank @Size(max = 500) String reason) {
}
