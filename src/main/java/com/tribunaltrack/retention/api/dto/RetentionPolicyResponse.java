package com.tribunaltrack.retention.api.dto;

import com.tribunaltrack.retention.app.RetentionPolicyView;
import java.time.Duration;
import java.util.Map;

public record RetentionPolicyResponse(boolean executionEnabled, boolean anonymisationEnabled,
        Map<String, Duration> categories, String notice) {

    public static RetentionPolicyResponse from(RetentionPolicyView view) {
        return new RetentionPolicyResponse(view.executionEnabled(), view.anonymisationEnabled(), view.categories(),
                view.notice());
    }
}
