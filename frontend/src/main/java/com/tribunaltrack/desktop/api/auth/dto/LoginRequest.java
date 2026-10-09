package com.tribunaltrack.desktop.api.auth.dto;

/** Request body for {@code POST /api/v1/auth/login} — matches the frozen backend contract. */
public record LoginRequest(String username, String password) {
}
