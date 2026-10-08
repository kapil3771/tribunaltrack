package com.tribunaltrack.retention.app;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Retention policy configuration (SEC-004). Disabled by default: with no
 * approved, legally-reviewed configuration the engine performs no archival and
 * no anonymisation, so the software is production-ready without asserting a
 * retention period that has not been established.
 *
 * <p>{@code categories} maps a {@link com.tribunaltrack.retention.domain.RetentionCategory}
 * name to a retention {@link Duration} (for example {@code CASE_RECORD: P3650D}).
 * A category absent from the map is never acted upon.
 */
@ConfigurationProperties("app.retention")
public class RetentionProperties {

    private boolean enabled = false;
    private boolean anonymisationEnabled = false;
    private Map<String, Duration> categories = new LinkedHashMap<>();

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public boolean isAnonymisationEnabled() {
        return anonymisationEnabled;
    }

    public void setAnonymisationEnabled(boolean anonymisationEnabled) {
        this.anonymisationEnabled = anonymisationEnabled;
    }

    public Map<String, Duration> getCategories() {
        return categories;
    }

    public void setCategories(Map<String, Duration> categories) {
        this.categories = categories == null ? new LinkedHashMap<>() : categories;
    }
}
