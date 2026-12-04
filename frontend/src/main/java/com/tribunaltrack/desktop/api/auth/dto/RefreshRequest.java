package com.tribunaltrack.desktop.api.auth.dto;

/** Request body for {@code POST /api/v1/auth/refresh} and {@code POST /api/v1/auth/logout}. */
public record RefreshRequest(String refreshToken) {
}
