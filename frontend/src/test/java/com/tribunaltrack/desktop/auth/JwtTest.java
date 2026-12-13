package com.tribunaltrack.desktop.auth;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtTest {

    private static String tokenWithPayload(String json) {
        Base64.Encoder encoder = Base64.getUrlEncoder().withoutPadding();
        String header = encoder.encodeToString("{\"alg\":\"RS256\"}".getBytes(StandardCharsets.UTF_8));
        String payload = encoder.encodeToString(json.getBytes(StandardCharsets.UTF_8));
        return header + "." + payload + ".signature";
    }

    @Test
    void readsIdentityAndPermissionsFromClaims() {
        String token = tokenWithPayload(
                "{\"sub\":\"admin\",\"uid\":42,\"role\":\"ADMIN\",\"perms\":[\"USER_READ\",\"AUDIT_READ\"]}");

        AuthenticatedUser user = Jwt.parseAccessToken(token);

        assertEquals(42L, user.userId());
        assertEquals("admin", user.username());
        assertEquals("ADMIN", user.role());
        assertEquals(2, user.permissions().size());
        assertTrue(user.permissions().contains("AUDIT_READ"));
    }

    @Test
    void toleratesMissingOptionalClaims() {
        AuthenticatedUser user = Jwt.parseAccessToken(tokenWithPayload("{\"sub\":\"clerk\"}"));

        assertNull(user.userId());
        assertEquals("clerk", user.username());
        assertTrue(user.permissions().isEmpty());
    }

    @Test
    void rejectsMalformedToken() {
        assertThrows(IllegalArgumentException.class, () -> Jwt.parseAccessToken("not-a-jwt"));
        assertThrows(IllegalArgumentException.class, () -> Jwt.parseAccessToken(""));
    }
}
