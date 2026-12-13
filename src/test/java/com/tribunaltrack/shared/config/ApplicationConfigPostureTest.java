package com.tribunaltrack.shared.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.boot.origin.OriginTrackedValue;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ClassPathResource;

/**
 * SEC-002: asserts the truthful security posture of the shipped configuration —
 * the application terminates no TLS and holds no certificates, and every secret
 * is an external placeholder with no in-repo default or fallback.
 */
class ApplicationConfigPostureTest {

    private final Map<String, Object> config = loadApplicationYaml();

    @Test
    void applicationDoesNotTerminateTlsItself() {
        assertThat(config).doesNotContainKey("server.ssl.enabled");
        assertThat(config).doesNotContainKey("server.ssl.key-store");
        assertThat(config).doesNotContainKey("server.ssl.key-store-password");
        assertThat(config).doesNotContainKey("server.ssl.key-password");
    }

    @Test
    void proxyForwardHeadersStrategyIsExposedAndDefaultsToNone() {
        assertThat(config)
                .containsEntry("server.forward-headers-strategy", "${SERVER_FORWARD_HEADERS_STRATEGY:none}");
    }

    @Test
    void productionSecretsHaveNoCommittedDefaults() {
        assertThat(config)
                .containsEntry("spring.datasource.username", "${DB_USERNAME}")
                .containsEntry("spring.datasource.password", "${DB_PASSWORD}")
                .containsEntry("security.jwt.private-key-location", "${JWT_PRIVATE_KEY_LOCATION}")
                .containsEntry("security.jwt.public-key-location", "${JWT_PUBLIC_KEY_LOCATION}")
                .containsEntry("security.pii.encryption-key", "${PII_ENCRYPTION_KEY}");
    }

    private static Map<String, Object> loadApplicationYaml() {
        Map<String, Object> flat = new LinkedHashMap<>();
        try {
            for (PropertySource<?> source :
                    new YamlPropertySourceLoader().load("application", new ClassPathResource("application.yml"))) {
                flatten("", source.getSource(), flat);
            }
        } catch (IOException e) {
            throw new IllegalStateException("Unable to load application.yml", e);
        }
        return flat;
    }

    @SuppressWarnings("unchecked")
    private static void flatten(String prefix, Object value, Map<String, Object> out) {
        if (value instanceof OriginTrackedValue tracked) {
            value = tracked.getValue();
        }
        if (value instanceof Map<?, ?> map) {
            for (Map.Entry<?, ?> entry : ((Map<Object, Object>) map).entrySet()) {
                String key = prefix.isEmpty()
                        ? String.valueOf(entry.getKey())
                        : prefix + "." + entry.getKey();
                flatten(key, entry.getValue(), out);
            }
        } else {
            out.put(prefix, value);
        }
    }
}
