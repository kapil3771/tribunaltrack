package com.tribunaltrack.desktop.auth;

/** Activation usability checks; the backend derives the policy from the stored activation. */
public final class StakeholderPasswords {
    private StakeholderPasswords() {}

    public static String validationMessage(String password) {
        if (password == null || password.isEmpty()) {
            return "Choose a password.";
        }
        if (password.length() < 10) {
            return "Use at least 10 characters. A passphrase is allowed; mixed character types are optional.";
        }
        if (password.length() > 128) {
            return "Use at most 128 characters.";
        }
        return null;
    }
}
