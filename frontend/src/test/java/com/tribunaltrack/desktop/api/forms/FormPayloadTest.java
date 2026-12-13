package com.tribunaltrack.desktop.api.forms;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FormPayloadTest {

    @Test
    void parsesJsonObject() throws Exception {
        Map<String, Object> payload = FormPayload.parseObject("{\"a\":1,\"b\":\"x\",\"c\":true}");

        assertEquals(1, payload.get("a"));
        assertEquals("x", payload.get("b"));
        assertEquals(true, payload.get("c"));
    }

    @Test
    void acceptsEmptyObjectForServerValidation() throws Exception {
        assertTrue(FormPayload.parseObject("{}").isEmpty());
    }

    @Test
    void rejectsBlank() {
        InvalidFormPayloadException ex = assertThrows(InvalidFormPayloadException.class,
                () -> FormPayload.parseObject("   "));
        assertTrue(ex.getMessage().toLowerCase().contains("required"));
    }

    @Test
    void rejectsNonObjectJson() {
        InvalidFormPayloadException ex = assertThrows(InvalidFormPayloadException.class,
                () -> FormPayload.parseObject("[1,2,3]"));
        assertTrue(ex.getMessage().contains("JSON object"));
    }

    @Test
    void rejectsMalformedJson() {
        assertThrows(InvalidFormPayloadException.class, () -> FormPayload.parseObject("{\"a\": }"));
    }
}
