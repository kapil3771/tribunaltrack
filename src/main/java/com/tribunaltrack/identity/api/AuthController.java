package com.tribunaltrack.identity.api;

import com.tribunaltrack.identity.api.dto.LoginRequest;
import com.tribunaltrack.identity.api.dto.RefreshRequest;
import com.tribunaltrack.identity.api.dto.TokenResponse;
import com.tribunaltrack.identity.app.AuthenticationService;
import com.tribunaltrack.identity.app.TokenPair;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Authentication endpoints (Blueprint §7 {@code Auth: POST(login) POST(refresh)
 * POST(logout)}). Login and refresh are public (no token yet); logout requires
 * authentication. Controllers hold no business logic — they delegate to
 * {@link AuthenticationService}.
 */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthenticationService authenticationService;

    public AuthController(AuthenticationService authenticationService) {
        this.authenticationService = authenticationService;
    }

    @PostMapping("/login")
    public TokenResponse login(
            @Valid @RequestBody LoginRequest request, HttpServletRequest httpRequest) {
        TokenPair tokens = authenticationService.login(
                request.username(), request.password(), clientKey(httpRequest));
        return TokenResponse.from(tokens);
    }

    /** Coarse caller discriminator for the login rate limiter (never audited as PII). */
    private static String clientKey(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            int comma = forwarded.indexOf(',');
            return (comma > 0 ? forwarded.substring(0, comma) : forwarded).trim();
        }
        return request.getRemoteAddr();
    }

    @PostMapping("/refresh")
    public TokenResponse refresh(@Valid @RequestBody RefreshRequest request) {
        TokenPair tokens = authenticationService.refresh(request.refreshToken());
        return TokenResponse.from(tokens);
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public ResponseEntity<Void> logout(@Valid @RequestBody RefreshRequest request) {
        authenticationService.logout(request.refreshToken());
        return ResponseEntity.noContent().build();
    }
}
