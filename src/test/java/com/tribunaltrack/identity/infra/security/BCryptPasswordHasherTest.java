package com.tribunaltrack.identity.infra.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.tribunaltrack.identity.domain.vo.HashedPassword;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/**
 * Verifies BCrypt password hashing (Blueprint §9). Hashing is salted (never
 * plaintext, distinct per call), the correct password matches its hash, and a
 * wrong password does not.
 */
class BCryptPasswordHasherTest {

    private final BCryptPasswordHasher hasher = new BCryptPasswordHasher(new BCryptPasswordEncoder());

    @Test
    void hashesAwayFromPlaintextAndMatches() {
        String raw = "correct horse battery staple";

        HashedPassword hashed = hasher.hash(raw);

        assertThat(hashed.value()).isNotBlank();
        assertThat(hashed.value()).isNotEqualTo(raw);
        assertThat(hasher.matches(raw, hashed)).isTrue();
    }

    @Test
    void rejectsWrongPassword() {
        HashedPassword hashed = hasher.hash("right-password");

        assertThat(hasher.matches("wrong-password", hashed)).isFalse();
    }

    @Test
    void saltMakesEachHashUnique() {
        String raw = "same-password";

        HashedPassword first = hasher.hash(raw);
        HashedPassword second = hasher.hash(raw);

        assertThat(first.value()).isNotEqualTo(second.value());
        assertThat(hasher.matches(raw, first)).isTrue();
        assertThat(hasher.matches(raw, second)).isTrue();
    }

    @Test
    void longAndMultibytePassphrasesUseEveryCharacterAndLegacyHashesStillWork() {
        for (String raw : new String[] {"a".repeat(128), "界".repeat(40)}) {
            var hashed = hasher.hash(raw);
            assertThat(hasher.matches(raw, hashed)).isTrue();
            assertThat(hasher.matches(raw.substring(0, raw.length() - 1) + "b", hashed)).isFalse();
        }
        var legacy = HashedPassword.ofHash(new BCryptPasswordEncoder().encode("legacy password"));
        assertThat(hasher.matches("legacy password", legacy)).isTrue();
    }
}
