package com.tribunaltrack.workflow.api.dto;
import jakarta.validation.constraints.NotBlank;
public record RecordMilestoneRequest(@NotBlank String milestone,@NotBlank String detail){}
