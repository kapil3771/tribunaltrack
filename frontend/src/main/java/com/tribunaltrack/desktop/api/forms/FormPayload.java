package com.tribunaltrack.desktop.api.forms;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.Map;

/**
 * Parses user-entered statutory form payloads. The backend accepts a free-form JSON object
 * validated server-side, so the client's only local responsibility is that the text is a
 * well-formed JSON object; all field-level and prerequisite validation stays with the server.
 */
public final class FormPayload {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final TypeReference<Map<String, Object>> OBJECT_TYPE = new TypeReference<>() { };

    private FormPayload() {
    }

    public static Map<String, Object> parseObject(String json) throws InvalidFormPayloadException {
        if (json == null || json.isBlank()) {
            throw new InvalidFormPayloadException("Form payload is required.");
        }
        try {
            var node = MAPPER.readTree(json);
            if (!node.isObject()) {
                throw new InvalidFormPayloadException("Form payload must be a JSON object.");
            }
            return MAPPER.convertValue(node, OBJECT_TYPE);
        } catch (JsonProcessingException e) {
            throw new InvalidFormPayloadException("Form payload is not valid JSON: " + e.getOriginalMessage());
        }
    }
}
