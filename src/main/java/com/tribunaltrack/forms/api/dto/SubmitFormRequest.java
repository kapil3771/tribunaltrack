package com.tribunaltrack.forms.api.dto;

import jakarta.validation.constraints.NotNull;
import java.util.Map;

public record SubmitFormRequest(@NotNull Map<String, Object> payload) {
}
