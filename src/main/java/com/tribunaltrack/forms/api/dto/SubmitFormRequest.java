package com.tribunaltrack.forms.api.dto;

import jakarta.validation.constraints.NotNull;
import java.util.Map;

/**
 * Form submission body. {@code insurancePolicyId} is required for Form XI, to
 * identify the policy the assigned insurer's decision applies to; it is ignored
 * for other forms.
 */
public record SubmitFormRequest(
        @NotNull Map<String, Object> payload,
        Long insurancePolicyId) {
}
