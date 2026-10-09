package com.tribunaltrack.desktop.auth;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Reads (does not verify) the claims of an RS256 access token for display and routing.
 * Verification remains the backend's responsibility; the client only needs the subject,
 * role and permissions.
 */
public final class Jwt {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private Jwt() {
    }

    public static AuthenticatedUser parseAccessToken(String token) {
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("Access token is missing");
        }
        String[] parts = token.split("\\.");
        if (parts.length < 2) {
            throw new IllegalArgumentException("Access token is not a well-formed JWT");
        }
        try {
            byte[] payloadBytes = Base64.getUrlDecoder().decode(parts[1]);
            JsonNode claims = MAPPER.readTree(new String(payloadBytes, StandardCharsets.UTF_8));

            Long userId = claims.hasNonNull("uid") ? claims.get("uid").asLong() : null;
            String username = claims.path("sub").asText(null);
            String role = claims.path("role").asText(null);

            Set<String> permissions = new LinkedHashSet<>();
            JsonNode perms = claims.path("perms");
            if (perms.isArray()) {
                perms.forEach(node -> permissions.add(node.asText()));
            }

            return new AuthenticatedUser(userId, username, role, permissions);
        } catch (Exception e) {
            throw new IllegalArgumentException("Unable to read access-token claims", e);
        }
    }
}
