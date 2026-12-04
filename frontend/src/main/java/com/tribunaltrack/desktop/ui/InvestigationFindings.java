package com.tribunaltrack.desktop.ui;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.json.JsonMapper;
import java.util.Map;

/** Human-readable capture over the existing serialized-JSON findings contract. */
final class InvestigationFindings {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private InvestigationFindings() {}

    static void encode(Map<String, Object> values, String key) {
        Object value = values.get(key);
        if (value == null) return;
        try { values.put(key, JSON.writeValueAsString(Map.of("narrative", value.toString()))); }
        catch (JsonProcessingException ex) { throw new IllegalArgumentException("Could not capture findings.", ex); }
    }

    static String display(String value) {
        if (value == null) return null;
        try {
            var json = JSON.readTree(value);
            if (json.isTextual()) return json.asText();
            if (json.has("narrative") && json.get("narrative").isTextual()) return json.get("narrative").asText();
        } catch (JsonProcessingException ignored) { /* Retain legacy plain text. */ }
        return value;
    }
}
