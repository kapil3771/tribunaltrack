package com.tribunaltrack.desktop.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AppConfigTest {

    @Test
    void packagedDefaultBaseUrlCanBeSetWithoutAPrebuild() {
        String previous = System.getProperty("tribunaltrack.api.defaultBaseUrl");
        try {
            System.setProperty("tribunaltrack.api.defaultBaseUrl", "https://tribunaltrack-api.onrender.com/");
            assertEquals("https://tribunaltrack-api.onrender.com/", AppConfig.defaultBaseUrl());
        } finally {
            if (previous == null) {
                System.clearProperty("tribunaltrack.api.defaultBaseUrl");
            } else {
                System.setProperty("tribunaltrack.api.defaultBaseUrl", previous);
            }
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"https://tribunal.example.org/", " http://localhost:8081 ",
            "http://127.0.0.1:8081", "http://[::1]:8081"})
    void acceptsHostedHttpsAndLocalDevelopment(String input) {
        String expected = input.trim().replaceFirst("/$", "");
        assertEquals(expected + "/api/v1/auth/login",
                AppConfig.forServerAddress(input).resolve("/api/v1/auth/login"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "tribunal.example.org", "http://tribunal.example.org",
            "https://user@tribunal.example.org", "https://tribunal.example.org:99999",
            "https://tribunal.example.org/api/v1", "https://tribunal.example.org?q=test",
            "https://tribunal.example.org/#login", "https://two words.example.org"})
    void rejectsInvalidOrUnencryptedRemoteAddresses(String input) {
        assertThrows(IllegalArgumentException.class, () -> AppConfig.forServerAddress(input));
    }
}
