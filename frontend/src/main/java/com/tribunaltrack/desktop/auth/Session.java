package com.tribunaltrack.desktop.auth;

import com.tribunaltrack.desktop.api.auth.dto.TokenResponse;

/** The authenticated session: the raw token bundle plus the decoded user identity. */
public record Session(TokenResponse tokens, AuthenticatedUser user) {

    public String accessToken() {
        return tokens.accessToken();
    }

    public String refreshToken() {
        return tokens.refreshToken();
    }
}
