package com.tribunaltrack.workflow.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Revive a closed case, recording the order that authorises revival. */
public record ReviveCaseRequest(@NotBlank @Size(max = 500) String orderReference) {
}
