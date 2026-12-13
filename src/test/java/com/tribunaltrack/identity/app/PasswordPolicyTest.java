package com.tribunaltrack.identity.app;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.tribunaltrack.identity.infra.security.IdentitySecurityProperties;
import com.tribunaltrack.shared.exception.ValidationException;
import org.junit.jupiter.api.Test;

class PasswordPolicyTest {

    private static IdentitySecurityProperties props(
            int min, boolean upper, boolean lower, boolean digit, boolean special) {
        return new IdentitySecurityProperties(
                new IdentitySecurityProperties.PasswordPolicy(min, 128, upper, lower, digit, special),
                IdentitySecurityProperties.Lockout.defaults(),
                IdentitySecurityProperties.RateLimit.defaults());
    }

    @Test
    void acceptsAPasswordMeetingAllRules() {
        PasswordPolicy policy = new PasswordPolicy(props(10, true, true, true, true));
        assertThatCode(() -> policy.validate("Str0ng-Password")).doesNotThrowAnyException();
    }

    @Test
    void rejectsTooShortMissingAndWeakPasswords() {
        PasswordPolicy policy = new PasswordPolicy(props(12, true, true, true, true));
        assertThatThrownBy(() -> policy.validate("Short1!")).isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> policy.validate(null)).isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> policy.validate("alllowercase1!")).isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> policy.validate("NoDigitsHere!")).isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> policy.validate("NoSpecial123")).isInstanceOf(ValidationException.class);
    }

    @Test
    void demoDefaultPolicyAcceptsTheDocumentedDemoCredential() {
        IdentitySecurityProperties defaults = new IdentitySecurityProperties(null, null, null);
        PasswordPolicy policy = new PasswordPolicy(defaults);
        assertThatCode(() -> policy.validate("admin-demo-password-1")).doesNotThrowAnyException();
    }

    @Test
    void stakeholderPassphrasesHaveRoleSpecificBoundsWithoutStaffComplexityRules() {
        var policy = new PasswordPolicy(props(12, true, true, true, true));
        for (String name : new String[] {"OWNER", "CLAIMANT"}) {
            var role = com.tribunaltrack.identity.domain.model.Role.rehydrate(1L,
                    com.tribunaltrack.identity.domain.vo.RoleName.of(name), name, java.util.Set.of());
            assertThatCode(() -> policy.validateForRole("abcdefghij", role)).doesNotThrowAnyException();
            assertThatCode(() -> policy.validateForRole("a".repeat(128), role)).doesNotThrowAnyException();
            assertThatThrownBy(() -> policy.validateForRole("a".repeat(9), role))
                    .isInstanceOf(ValidationException.class);
            assertThatThrownBy(() -> policy.validateForRole("a".repeat(129), role))
                    .isInstanceOf(ValidationException.class);
        }
        var staff = com.tribunaltrack.identity.domain.model.Role.rehydrate(2L,
                com.tribunaltrack.identity.domain.vo.RoleName.of("IO"), "IO", java.util.Set.of());
        assertThatThrownBy(() -> policy.validateForRole("abcdefghijkl", staff))
                .isInstanceOf(ValidationException.class);
    }
}
