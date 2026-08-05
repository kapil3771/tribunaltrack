package com.tribunaltrack.identity.api;

import com.tribunaltrack.identity.api.dto.LoginRequest;
import com.tribunaltrack.identity.api.dto.RefreshRequest;
import com.tribunaltrack.identity.api.dto.TokenResponse;
import com.tribunaltrack.identity.app.AuthenticationService;
import com.tribunaltrack.identity.app.TokenPair;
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
    public TokenResponse login(@Valid @RequestBody LoginRequest request) {
        TokenPair tokens = authenticationService.login(request.username(), request.password());
        return TokenResponse.from(tokens);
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
