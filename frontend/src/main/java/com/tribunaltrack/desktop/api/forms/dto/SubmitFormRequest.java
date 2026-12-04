package com.tribunaltrack.desktop.api.forms.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.Map;

/**
 * Request body for {@code POST /api/v1/cases/{caseId}/forms/{formNumber}}. Mirrors the
 * backend {@code forms.api.dto.SubmitFormRequest}: a free-form statutory payload validated by
 * the server, plus an optional {@code insurancePolicyId} that is only meaningful for Form XI.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record SubmitFormRequest(Map<String, Object> payload, Long insurancePolicyId) {
}
