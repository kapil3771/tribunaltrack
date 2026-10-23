package com.tribunaltrack.identity.infra.security;

import com.tribunaltrack.identity.app.port.AccessTokenService;
import com.tribunaltrack.identity.app.port.AuthenticatedPrincipal;
import com.tribunaltrack.identity.app.port.IssuedAccessToken;
import com.tribunaltrack.identity.domain.model.User;
import com.tribunaltrack.identity.domain.repository.UserRepository;
import com.tribunaltrack.identity.domain.vo.PermissionCode;
import com.tribunaltrack.shared.exception.AuthenticationException;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * RS256 JWT access-token service (Blueprint §9). Signs with the private key and
 * verifies with the public key from {@link RsaKeyProvider}; embeds the subject
 * identity, role, and permission codes as client hints. Verification reloads
 * the account's current enabled state, role and grants for backend authorization.
 */
@Service
public class JwtAccessTokenService implements AccessTokenService {

    private static final String CLAIM_USER_ID = "uid";
    private static final String CLAIM_ROLE = "role";
    private static final String CLAIM_PERMISSIONS = "perms";

    private final RsaKeyProvider keys;
    private final JwtProperties properties;
    private final UserRepository users;

    public JwtAccessTokenService(RsaKeyProvider keys, JwtProperties properties, UserRepository users) {
        this.keys = keys;
        this.properties = properties;
        this.users = users;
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
    @Transactional(readOnly = true)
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
            if (userId == null) {
                throw new AuthenticationException("Access token has no account");
            }
            User user = users.findById(userId)
                    .filter(User::canAuthenticate)
                    .filter(current -> current.username().value().equals(claims.getSubject()))
                    .orElseThrow(() -> new AuthenticationException("Account is no longer active"));
            // Signed claims establish identity; current persisted grants establish authority.
            // This applies to HTTP and STOMP authentication, including already-issued JWTs.
            Set<String> permissions = user.effectivePermissions().stream()
                    .map(PermissionCode::value).collect(Collectors.toUnmodifiableSet());
            return new AuthenticatedPrincipal(user.id(), user.username().value(),
                    user.role().name().value(), permissions);
        } catch (ExpiredJwtException e) {
            throw new AuthenticationException("Access token has expired");
        } catch (JwtException | IllegalArgumentException e) {
            throw new AuthenticationException("Access token is invalid");
        }
    }

}
