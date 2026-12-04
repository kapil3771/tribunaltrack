package com.tribunaltrack.postaward.api.dto;

import com.tribunaltrack.postaward.domain.vo.ObligationCategory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/**
 * Create a post-award obligation. The responsible party is derived from the
 * category, so it is not client-supplied. {@code dueDateSource} is required
 * whenever {@code dueDate} is present (enforced in the domain): a verified
 * Annexure XIII clause or a Tribunal-order reference.
 */
public record CreateObligationRequest(
        @NotNull ObligationCategory category,
        Long awardId,
        @NotBlank @Size(max = 200) String recipient,
        LocalDate dueDate,
        @Size(max = 200) String dueDateSource) {
}
