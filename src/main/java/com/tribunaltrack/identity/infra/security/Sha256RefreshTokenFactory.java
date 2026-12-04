package com.tribunaltrack.identity.infra.security;

import com.tribunaltrack.identity.app.port.RefreshTokenFactory;
import com.tribunaltrack.identity.domain.vo.TokenHash;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import org.springframework.stereotype.Service;

/**
 * Mints high-entropy refresh-token secrets and hashes them with SHA-256
 * (Blueprint §9: hashed at rest). The 256-bit random secret has enough entropy
 * that a fast hash is sufficient — bcrypt is reserved for low-entropy passwords.
 */
@Service
public class Sha256RefreshTokenFactory implements RefreshTokenFactory {

    private static final int SECRET_BYTES = 32; // 256 bits
    private final SecureRandom random = new SecureRandom();

    @Override
    public MintedRefreshToken mint() {
        byte[] secret = new byte[SECRET_BYTES];
        random.nextBytes(secret);
        String rawValue = Base64.getUrlEncoder().withoutPadding().encodeToString(secret);
        return new MintedRefreshToken(rawValue, hash(rawValue));
    }

    @Override
    public TokenHash hash(String rawValue) {
        if (rawValue == null || rawValue.isBlank()) {
            // Defensive: never hash a blank secret into a lookupable value.
            throw new IllegalArgumentException("Refresh-token value must not be blank");
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashed = digest.digest(rawValue.getBytes(StandardCharsets.UTF_8));
            return TokenHash.ofHash(Base64.getUrlEncoder().withoutPadding().encodeToString(hashed));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", e);
        }
    }
}
