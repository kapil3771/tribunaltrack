package com.tribunaltrack.identity.infra.security;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Bound security configuration (Blueprint §9). Key material locations come from
 * the environment (checklist §3 — no secrets in source); token lifetimes and
 * issuer are policy values with §9 defaults (15-min access token).
 *
 * @param issuer               JWT {@code iss} claim value
 * @param accessTokenTtl       access-token validity (§9: 15 minutes)
 * @param refreshTokenTtl      refresh-token validity before forced re-login
 * @param privateKeyLocation   Spring resource for the RS256 private key (PKCS#8 PEM)
 * @param publicKeyLocation    Spring resource for the RS256 public key (X.509 PEM)
 */
@ConfigurationProperties(prefix = "security.jwt")
public record JwtProperties(
        String issuer,
        Duration accessTokenTtl,
        Duration refreshTokenTtl,
        String privateKeyLocation,
        String publicKeyLocation) {

    public JwtProperties {
        issuer = (issuer == null || issuer.isBlank()) ? "tribunaltrack" : issuer;
        accessTokenTtl = accessTokenTtl == null ? Duration.ofMinutes(15) : accessTokenTtl;
        refreshTokenTtl = refreshTokenTtl == null ? Duration.ofDays(7) : refreshTokenTtl;
    }
}
