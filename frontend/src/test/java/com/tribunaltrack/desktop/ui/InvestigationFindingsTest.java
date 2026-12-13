package com.tribunaltrack.desktop.ui;

import com.fasterxml.jackson.databind.json.JsonMapper;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class InvestigationFindingsTest {
    @Test void encodesHumanTextWithoutRequiringJsonInputAndReloadsNarrative() throws Exception {
        String narrative = "Scan: \"fracture\"\nReview \\ follow-up";
        var values = new LinkedHashMap<String, Object>(Map.of("clinicalFindingsJson", narrative));
        InvestigationFindings.encode(values, "clinicalFindingsJson");
        String encoded = values.get("clinicalFindingsJson").toString();
        assertEquals(narrative, JsonMapper.builder().build().readTree(encoded).get("narrative").asText());
        assertEquals(narrative, InvestigationFindings.display(encoded));
    }
    @Test void preservesUnrecordedLegacyAndStructuredFindings() {
        var values = new LinkedHashMap<String, Object>(); values.put("findingsJson", null);
        InvestigationFindings.encode(values, "findingsJson");
        assertNull(values.get("findingsJson"));
        assertNull(InvestigationFindings.display(null));
        assertEquals("legacy text", InvestigationFindings.display("legacy text"));
        assertEquals("{\"brakes\":\"working\"}", InvestigationFindings.display("{\"brakes\":\"working\"}"));
        assertEquals("value", InvestigationFindings.display("\"value\""));
    }
}
