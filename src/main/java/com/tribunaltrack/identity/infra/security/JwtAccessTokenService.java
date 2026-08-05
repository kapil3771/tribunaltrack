package com.tribunaltrack.identity.infra.security;

import com.tribunaltrack.identity.app.port.AccessTokenService;
import com.tribunaltrack.identity.app.port.AuthenticatedPrincipal;
import com.tribunaltrack.identity.app.port.IssuedAccessToken;
import com.tribunaltrack.identity.domain.model.User;
import com.tribunaltrack.identity.domain.vo.PermissionCode;
import com.tribunaltrack.shared.exception.AuthenticationException;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import java.time.Instant;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/**
 * RS256 JWT access-token service (Blueprint §9). Signs with the private key and
 * verifies with the public key from {@link RsaKeyProvider}; embeds the subject
 * identity, role, and permission codes as claims for stateless RBAC.
 */
@Service
public class JwtAccessTokenService implements AccessTokenService {

    private static final String CLAIM_USER_ID = "uid";
    private static final String CLAIM_ROLE = "role";
    private static final String CLAIM_PERMISSIONS = "perms";

    private final RsaKeyProvider keys;
    private final JwtProperties properties;

    public JwtAccessTokenService(RsaKeyProvider keys, JwtProperties properties) {
        this.keys = keys;
        this.properties = properties;
    }

    @Override
    public IssuedAccessToken issue(User user) {
        Instant issuedAt = Instant.now();
        Instant expiresAt = issuedAt.plus(properties.accessTokenTtl());
        List<String> permissions = user.effectivePermissions().stream()
                .map(PermissionCode::value)
                .sorted()
                .toList();

        String jwt = Jwts.builder()
                .issuer(properties.issuer())
                .subject(user.username().value())
                .claim(CLAIM_USER_ID, user.id())
                .claim(CLAIM_ROLE, user.role().name().value())
                .claim(CLAIM_PERMISSIONS, permissions)
                .issuedAt(Date.from(issuedAt))
                .expiration(Date.from(expiresAt))
                .signWith(keys.privateKey(), Jwts.SIG.RS256)
                .compact();

        return new IssuedAccessToken(jwt, issuedAt, expiresAt);
    }

    @Override
    public AuthenticatedPrincipal verify(String compactToken) {
        try {
            Jws<Claims> jws = Jwts.parser()
                    .verifyWith(keys.publicKey())
                    .requireIssuer(properties.issuer())
                    .build()
                    .parseSignedClaims(compactToken);

            Claims claims = jws.getPayload();
            Long userId = claims.get(CLAIM_USER_ID, Number.class) == null
                    ? null
                    : claims.get(CLAIM_USER_ID, Number.class).longValue();
            String role = claims.get(CLAIM_ROLE, String.class);
            Set<String> permissions = extractPermissions(claims);

            return new AuthenticatedPrincipal(userId, claims.getSubject(), role, permissions);
        } catch (ExpiredJwtException e) {
            throw new AuthenticationException("Access token has expired");
        } catch (JwtException | IllegalArgumentException e) {
            throw new AuthenticationException("Access token is invalid");
        }
    }

    @SuppressWarnings("unchecked")
    private static Set<String> extractPermissions(Claims claims) {
        Object raw = claims.get(CLAIM_PERMISSIONS);
        if (raw instanceof List<?> list) {
            return list.stream()
                    .map(String::valueOf)
                    .collect(Collectors.toCollection(LinkedHashSet::new));
        }
        return Set.of();
    }
}
