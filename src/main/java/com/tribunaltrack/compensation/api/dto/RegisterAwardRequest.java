package com.tribunaltrack.compensation.api.dto;
import jakarta.validation.constraints.NotBlank; import java.time.LocalDate; import jakarta.validation.constraints.NotNull;
public record RegisterAwardRequest(@NotNull LocalDate entryDate,@NotBlank String registerPageNo){}
