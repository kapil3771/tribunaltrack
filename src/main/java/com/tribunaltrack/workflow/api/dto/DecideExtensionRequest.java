package com.tribunaltrack.workflow.api.dto;
import jakarta.validation.constraints.NotBlank; import jakarta.validation.constraints.NotNull;
public record DecideExtensionRequest(@NotNull Boolean approved,@NotBlank String decisionReason){}
