package com.tribunaltrack.compensation.api.dto;
import com.tribunaltrack.compensation.domain.vo.AwardBasis; import jakarta.validation.constraints.*;
public record CreateAwardRequest(@NotNull Long computationId,@NotNull AwardBasis basis,@Size(max=2000) String reasons){}
