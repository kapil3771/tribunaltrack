package com.tribunaltrack.desktop.auth;

import com.tribunaltrack.desktop.api.ApiException;
import com.tribunaltrack.desktop.api.auth.AuthApi;
import com.tribunaltrack.desktop.api.auth.dto.TokenResponse;

import java.util.Optional;

/**
 * Session lifecycle for the desktop client: authenticates against the backend, decodes
 * the token claims for the UI, and coordinates logout. Backend refresh-token rotation is
 * supported by {@link #refresh()} for later use.
 */
public final class AuthService {

    private final AuthApi authApi;
    private volatile Session session;

    public AuthService(AuthApi authApi) {
        this.authApi = authApi;
    }

    public Session login(String username, String password) throws ApiException {
        TokenResponse tokens = authApi.login(username, password);
        AuthenticatedUser user = Jwt.parseAccessToken(tokens.accessToken());
        Session newSession = new Session(tokens, user);
        this.session = newSession;
        return newSession;
    }

    /** Rotate the access token before expiry; the presented refresh token is revoked by the backend. */
    public Session refresh() throws ApiException {
        Session current = requireSession();
        TokenResponse tokens = authApi.refresh(current.refreshToken());
        AuthenticatedUser user = Jwt.parseAccessToken(tokens.accessToken());
        Session refreshed = new Session(tokens, user);
        this.session = refreshed;
        return refreshed;
    }

    /**
     * Ends the session. The backend call is best-effort: local state is always cleared so
     * the user can never get stuck signed in.
     */
    public void logout() {
        Session current = this.session;
        this.session = null;
        if (current != null) {
            try {
                authApi.logout(current.refreshToken(), current.accessToken());
            } catch (ApiException ignored) {
                // Offline or already-revoked token: clearing local state is sufficient.
            }
        }
    }

    /**
     * Discards the local session without calling the backend. Used when the backend
     * rejects the current token (expired / unauthorized) so the UI can return to login
     * consistently across screens.
     */
    public void invalidateSession() {
        this.session = null;
    }

    public Optional<Session> currentSession() {
        return Optional.ofNullable(session);
    }

    /** The current bearer token, if a session is active — supplied to API calls. */
    public Optional<String> accessToken() {
        return currentSession().map(Session::accessToken);
    }

    public boolean isAuthenticated() {
        return session != null;
    }

    private Session requireSession() {
        Session current = session;
        if (current == null) {
            throw new IllegalStateException("No active session");
        }
        return current;
    }
}
