package com.tribunaltrack.desktop.api.auth;

import com.tribunaltrack.desktop.api.ApiClient;
import com.tribunaltrack.desktop.api.ApiException;
import com.tribunaltrack.desktop.api.auth.dto.LoginRequest;
import com.tribunaltrack.desktop.api.auth.dto.RefreshRequest;
import com.tribunaltrack.desktop.api.auth.dto.TokenResponse;

/** Typed bindings for the frozen {@code /api/v1/auth} endpoints. */
public final class AuthApi {

    private static final String LOGIN = "/api/v1/auth/login";
    private static final String REFRESH = "/api/v1/auth/refresh";
    private static final String LOGOUT = "/api/v1/auth/logout";

    private final ApiClient client;

    public AuthApi(ApiClient client) {
        this.client = client;
    }

    public TokenResponse login(String username, String password) throws ApiException {
        return client.postJson(LOGIN, new LoginRequest(username, password), TokenResponse.class, null,
                ApiClient.SERVER_START_TIMEOUT);
    }

    public TokenResponse refresh(String refreshToken) throws ApiException {
        return client.postJson(REFRESH, new RefreshRequest(refreshToken), TokenResponse.class, null,
                ApiClient.SERVER_START_TIMEOUT);
    }

    public void logout(String refreshToken, String accessToken) throws ApiException {
        client.postJsonNoContent(LOGOUT, new RefreshRequest(refreshToken), accessToken);
    }
}
