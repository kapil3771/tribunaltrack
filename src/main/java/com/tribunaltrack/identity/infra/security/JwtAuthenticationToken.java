package com.tribunaltrack.identity.infra.security;

import com.tribunaltrack.identity.app.port.AuthenticatedPrincipal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.authentication.AbstractAuthenticationToken;

/**
 * Authentication holding a verified {@link AuthenticatedPrincipal}. Its
 * authorities are the granted permission codes plus the {@code ROLE_<name>}
 * role authority, so both {@code hasAuthority('USER_READ')} and
 * {@code hasRole('ADMIN')} expressions work (Blueprint §9 RBAC).
 */
public class JwtAuthenticationToken extends AbstractAuthenticationToken {

    private final transient AuthenticatedPrincipal principal;

    public JwtAuthenticationToken(AuthenticatedPrincipal principal) {
        super(buildAuthorities(principal));
        this.principal = principal;
        setAuthenticated(true);
    }

    private static Collection<GrantedAuthority> buildAuthorities(AuthenticatedPrincipal principal) {
        List<GrantedAuthority> authorities = new ArrayList<>();
        if (principal.roleName() != null) {
            authorities.add(new SimpleGrantedAuthority("ROLE_" + principal.roleName()));
        }
        for (String permission : principal.permissions()) {
            authorities.add(new SimpleGrantedAuthority(permission));
        }
        return authorities;
    }

    @Override
    public Object getCredentials() {
        return null; // credentials are not retained post-verification
    }

    @Override
    public AuthenticatedPrincipal getPrincipal() {
        return principal;
    }

    @Override
    public String getName() {
        return principal.username();
    }
}
