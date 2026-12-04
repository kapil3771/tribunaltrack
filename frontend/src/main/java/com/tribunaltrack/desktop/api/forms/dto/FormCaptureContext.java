package com.tribunaltrack.desktop.api.forms.dto;

import java.util.List;
import java.util.Map;

/** Choices are computed by the backend using the current role, case and assignment. */
public record FormCaptureContext(String natureOfAccident, Map<String, Object> caseFields,
        List<Option> claimants, List<Option> vehicles, List<Option> policies, List<Option> documents,
        List<String> submittedForms) {
    public record Option(Long id, String label) {}
}
