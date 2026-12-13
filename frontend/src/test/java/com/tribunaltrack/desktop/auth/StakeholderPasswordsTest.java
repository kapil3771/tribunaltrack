package com.tribunaltrack.desktop.auth;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class StakeholderPasswordsTest {
    @Test
    void activationAcceptsPassphrasesWithinBackendBounds() {
        assertNull(StakeholderPasswords.validationMessage("abcdefghij"));
        assertNull(StakeholderPasswords.validationMessage("a".repeat(128)));
        assertNotNull(StakeholderPasswords.validationMessage(null));
        assertNotNull(StakeholderPasswords.validationMessage("a".repeat(9)));
        assertNotNull(StakeholderPasswords.validationMessage("a".repeat(129)));
    }
}
