package com.tribunaltrack.workflow.api.dto;
import jakarta.validation.constraints.NotBlank;
public record TransitionRequest(@NotBlank String targetStatus,String reason) {}
