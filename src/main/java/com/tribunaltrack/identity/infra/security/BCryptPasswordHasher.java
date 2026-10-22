package com.tribunaltrack.identity.infra.security;

import com.tribunaltrack.identity.domain.service.PasswordHasher;
import com.tribunaltrack.identity.domain.vo.HashedPassword;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;

/**
 * Infra adapter implementing the {@link PasswordHasher} domain port via Spring
 * Security's {@link PasswordEncoder} (bcrypt) — Blueprint §9 password hashing.
 * Keeps the encoding algorithm out of the domain/app layers.
 */
@Service
public class BCryptPasswordHasher implements PasswordHasher {

    private static final String LONG_PASSWORD_PREFIX = "$tt-bcrypt-sha256$";

    private final PasswordEncoder passwordEncoder;

    public BCryptPasswordHasher(PasswordEncoder passwordEncoder) {
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public HashedPassword hash(CharSequence rawPassword) {
        // BCrypt has a 72-byte input limit. Version only new long passwords so
        // every character in a long passphrase matters; existing BCrypt hashes
        // keep their original verification path and require no migration.
        if (rawPassword.toString().getBytes(StandardCharsets.UTF_8).length > 72) {
            return HashedPassword.ofHash(LONG_PASSWORD_PREFIX
                    + passwordEncoder.encode(prehash(rawPassword)));
        }
        return HashedPassword.ofHash(passwordEncoder.encode(rawPassword));
    }

    @Override
    public boolean matches(CharSequence rawPassword, HashedPassword hashed) {
        if (hashed.value().startsWith(LONG_PASSWORD_PREFIX)) {
            return passwordEncoder.matches(prehash(rawPassword),
                    hashed.value().substring(LONG_PASSWORD_PREFIX.length()));
        }
        return passwordEncoder.matches(rawPassword, hashed.value());
    }

    private static String prehash(CharSequence rawPassword) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            digest.update("TribunalTrack long password\0".getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(
                    digest.digest(rawPassword.toString().getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is unavailable", ex);
        }
    }
}
