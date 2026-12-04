package com.tribunaltrack.compensation.api.dto;
import com.tribunaltrack.compensation.domain.vo.AwardBasis; import jakarta.validation.constraints.*;
public record CreateAwardRequest(@NotNull Long computationId,@NotNull AwardBasis basis,@NotBlank @Size(max=32000) String reasons){}
