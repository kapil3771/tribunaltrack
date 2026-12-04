package com.tribunaltrack.identity.domain.service;

import com.tribunaltrack.identity.domain.vo.HashedPassword;

/**
 * Domain port for password hashing (Blueprint §9 password hashing). The
 * implementation (bcrypt via Spring Security's {@code PasswordEncoder}) lives in
 * infra, keeping the domain/app layers free of the encoding algorithm.
 */
public interface PasswordHasher {

    /** Hashes a raw plaintext password. */
    HashedPassword hash(CharSequence rawPassword);

    /** Verifies a raw password against a stored hash. */
    boolean matches(CharSequence rawPassword, HashedPassword hashed);
}
