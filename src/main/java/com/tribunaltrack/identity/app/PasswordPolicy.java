package com.tribunaltrack.identity.app;

import com.tribunaltrack.identity.infra.security.IdentitySecurityProperties;
import com.tribunaltrack.identity.domain.model.Role;
import com.tribunaltrack.shared.exception.ValidationException;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * SEC-005 configurable password policy, applied wherever a plaintext password
 * enters the system (user provisioning, administrative reset). The raw password
 * is never stored or logged; only validation messages are produced.
 */
@Component
public class PasswordPolicy {

    public static final int STAKEHOLDER_MIN_LENGTH = 10;
    public static final int STAKEHOLDER_MAX_LENGTH = 128;

    private final IdentitySecurityProperties.PasswordPolicy policy;

    public PasswordPolicy(IdentitySecurityProperties properties) {
        this.policy = properties.passwordPolicy();
    }

    /** Validates the password, throwing a 400 with per-rule messages on failure. */
    public void validate(String rawPassword) {
        validate(rawPassword, policy.minLength(), policy.maxLength(), false);
    }

    /** The caller resolves the account's role from the role repository, never a username. */
    public void validateForRole(String rawPassword, Role role) {
        String name = role.name().value();
        if ("OWNER".equals(name) || "CLAIMANT".equals(name)) {
            validateStakeholder(rawPassword);
        } else {
            validate(rawPassword);
        }
    }

    /** Used only after a stored activation has established the stakeholder role. */
    public void validateStakeholder(String rawPassword) {
        validate(rawPassword, STAKEHOLDER_MIN_LENGTH, STAKEHOLDER_MAX_LENGTH, true);
    }

    private void validate(String rawPassword, int min, int max, boolean stakeholder) {
        Map<String, String> errors = new LinkedHashMap<>();
        if (rawPassword == null || rawPassword.isEmpty()) {
            errors.put("password", "password is required");
        } else {
            if (rawPassword.length() < min) {
                errors.put("password", "password must be at least " + min + " characters");
            } else if (rawPassword.length() > max) {
                errors.put("password", "password must be at most " + max + " characters");
            }
            if (!stakeholder && policy.requireUpper() && rawPassword.chars().noneMatch(Character::isUpperCase)) {
                errors.put("password.upper", "password must contain an uppercase letter");
            }
            if (!stakeholder && policy.requireLower() && rawPassword.chars().noneMatch(Character::isLowerCase)) {
                errors.put("password.lower", "password must contain a lowercase letter");
            }
            if (!stakeholder && policy.requireDigit() && rawPassword.chars().noneMatch(Character::isDigit)) {
                errors.put("password.digit", "password must contain a digit");
            }
            if (!stakeholder && policy.requireSpecial() && rawPassword.chars().noneMatch(c -> !Character.isLetterOrDigit(c))) {
                errors.put("password.special", "password must contain a special character");
            }
        }
        if (!errors.isEmpty()) {
            throw new ValidationException("Password does not satisfy the security policy", errors);
        }
    }
}
