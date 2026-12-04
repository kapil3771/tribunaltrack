package com.tribunaltrack.identity.app.port;

import com.tribunaltrack.identity.domain.model.User;

/**
 * Port for issuing and verifying RS256 JWT access tokens (Blueprint §9). The
 * JJWT-based implementation lives in infra, keeping the app layer free of the
 * token library.
 */
public interface AccessTokenService {

    /** Issues a signed access token embedding the user's identity, role, and permissions. */
    IssuedAccessToken issue(User user);

    /**
     * Verifies a compact JWT (signature + expiry + issuer) and returns its
     * principal.
     *
     * @throws com.tribunaltrack.shared.exception.AuthenticationException if invalid or expired
     */
    AuthenticatedPrincipal verify(String compactToken);
}
