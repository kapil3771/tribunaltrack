package com.tribunaltrack.identity.infra.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.tribunaltrack.identity.app.port.RefreshTokenFactory.MintedRefreshToken;
import com.tribunaltrack.identity.domain.vo.TokenHash;
import org.junit.jupiter.api.Test;

/**
 * Verifies refresh-token minting/hashing (Blueprint §9: hashed at rest). The raw
 * secret is high-entropy and unique per mint; hashing is deterministic so a
 * presented secret re-hashes to the stored value for lookup, and blanks are
 * rejected so a missing secret can never resolve to a stored hash.
 */
class Sha256RefreshTokenFactoryTest {

    private final Sha256RefreshTokenFactory factory = new Sha256RefreshTokenFactory();

    @Test
    void mintProducesRawSecretAndItsHash() {
        MintedRefreshToken minted = factory.mint();

        assertThat(minted.rawValue()).isNotBlank();
        assertThat(minted.hash()).isNotNull();
        // The stored hash must match re-hashing the raw secret (lookup on refresh).
        assertThat(factory.hash(minted.rawValue())).isEqualTo(minted.hash());
    }

    @Test
    void hashingIsDeterministic() {
        String raw = "some-presented-refresh-secret";

        assertThat(factory.hash(raw)).isEqualTo(factory.hash(raw));
    }

    @Test
    void distinctMintsYieldDistinctSecretsAndHashes() {
        MintedRefreshToken a = factory.mint();
        MintedRefreshToken b = factory.mint();

        assertThat(a.rawValue()).isNotEqualTo(b.rawValue());
        assertThat(a.hash()).isNotEqualTo(b.hash());
    }

    @Test
    void differentSecretsHashDifferently() {
        TokenHash first = factory.hash("secret-one");
        TokenHash second = factory.hash("secret-two");

        assertThat(first).isNotEqualTo(second);
    }

    @Test
    void rejectsBlankSecret() {
        assertThatThrownBy(() -> factory.hash("  "))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
