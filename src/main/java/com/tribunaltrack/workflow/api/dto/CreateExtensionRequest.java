package com.tribunaltrack.workflow.api.dto;
import jakarta.validation.constraints.*; import java.time.LocalDate;
public record CreateExtensionRequest(@NotNull Long deadlineId,@NotNull @Future LocalDate requestedDate,@NotBlank @Size(max=2000) String justification){}
