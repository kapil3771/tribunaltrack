package com.tribunaltrack.identity.infra.security;

import com.tribunaltrack.identity.domain.service.PasswordHasher;
import com.tribunaltrack.identity.domain.vo.HashedPassword;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * Infra adapter implementing the {@link PasswordHasher} domain port via Spring
 * Security's {@link PasswordEncoder} (bcrypt) — Blueprint §9 password hashing.
 * Keeps the encoding algorithm out of the domain/app layers.
 */
@Service
public class BCryptPasswordHasher implements PasswordHasher {

    private final PasswordEncoder passwordEncoder;

    public BCryptPasswordHasher(PasswordEncoder passwordEncoder) {
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public HashedPassword hash(CharSequence rawPassword) {
        return HashedPassword.ofHash(passwordEncoder.encode(rawPassword));
    }

    @Override
    public boolean matches(CharSequence rawPassword, HashedPassword hashed) {
        return passwordEncoder.matches(rawPassword, hashed.value());
    }
}
