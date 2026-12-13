package com.tribunaltrack.shared.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import com.tribunaltrack.identity.infra.security.JwtProperties;
import com.tribunaltrack.identity.infra.security.RsaKeyProvider;
import com.tribunaltrack.shared.security.pii.PiiCipher;
import com.tribunaltrack.shared.security.pii.PiiEncryptionConfig;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.io.DefaultResourceLoader;

/**
 * SEC-002: required cryptographic secrets must fail startup when absent or
 * malformed, and the failure must not disclose the secret value. All values here
 * are synthetic.
 */
class SecretsStartupValidationTest {

    @Test
    void missingPiiKeyFailsConfiguration() {
        new ApplicationContextRunner()
                .withUserConfiguration(PiiEncryptionConfig.class)
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void malformedPiiKeyFailureDoesNotRevealKeyMaterial() {
        String wrongLengthKey = Base64.getEncoder().encodeToString(new byte[16]);

        IllegalStateException error = catchThrowableOfType(
                IllegalStateException.class, () -> new PiiCipher(wrongLengthKey));

        assertThat(error).isNotNull();
        assertThat(fullMessage(error)).doesNotContain(wrongLengthKey);
    }

    @Test
    void missingJwtKeyLocationFailsFast() {
        JwtProperties properties =
                new JwtProperties("tribunaltrack", Duration.ofMinutes(15), Duration.ofDays(7), "  ", null);

        IllegalStateException error = catchThrowableOfType(
                IllegalStateException.class, () -> new RsaKeyProvider(properties, new DefaultResourceLoader()));

        assertThat(error).isNotNull();
        assertThat(fullMessage(error)).contains("must be configured");
    }

    @Test
    void malformedJwtKeyFailureDoesNotRevealFileContents(@TempDir Path dir) throws IOException {
        String secretLookingBody = Base64.getEncoder()
                .encodeToString("synthetic-material-should-not-appear-in-errors".getBytes(StandardCharsets.UTF_8));
        Path keyFile = dir.resolve("bad-private.pem");
        Files.writeString(
                keyFile,
                "-----BEGIN PRIVATE KEY-----\n" + secretLookingBody + "\n-----END PRIVATE KEY-----\n");

        JwtProperties properties = new JwtProperties(
                "tribunaltrack",
                Duration.ofMinutes(15),
                Duration.ofDays(7),
                "file:" + keyFile,
                "file:" + keyFile);

        IllegalStateException error = catchThrowableOfType(
                IllegalStateException.class, () -> new RsaKeyProvider(properties, new DefaultResourceLoader()));

        assertThat(error).isNotNull();
        assertThat(fullMessage(error)).doesNotContain(secretLookingBody);
    }

    private static String fullMessage(Throwable throwable) {
        StringBuilder sb = new StringBuilder();
        for (Throwable t = throwable; t != null; t = t.getCause()) {
            sb.append(t.getMessage()).append(" | ");
        }
        return sb.toString();
    }
}
