package com.tribunaltrack.identity.domain.model;

import com.tribunaltrack.identity.domain.vo.HashedPassword;
import com.tribunaltrack.identity.domain.vo.PermissionCode;
import com.tribunaltrack.identity.domain.vo.Username;
import com.tribunaltrack.shared.exception.ValidationException;
import java.time.Instant;
import java.util.Objects;
import java.util.Set;

/**
 * User aggregate root (Blueprint §2 Identity owns {@code User}; §4 {@code users}
 * table, M:1 {@code role}; §9 authn/RBAC subject).
 *
 * <p>Holds credentials ({@link Username} + {@link HashedPassword}), the assigned
 * {@link Role}, and account-status flags consumed by the security adapter.
 * Business rules (enable/disable, lock, password change, role assignment) are
 * expressed as aggregate methods. Framework-free — no Spring/JPA.
 */
public final class User {

    private final Long id;
    private final Username username;
    private HashedPassword password;
    private String displayName;
    private String email;
    private Role role;
    private boolean enabled;
    private boolean locked;
    private Instant lastLoginAt;

    private User(
            Long id,
            Username username,
            HashedPassword password,
            String displayName,
            String email,
            Role role,
            boolean enabled,
            boolean locked,
            Instant lastLoginAt) {
        this.username = Objects.requireNonNull(username, "username");
        this.password = Objects.requireNonNull(password, "password");
        this.role = Objects.requireNonNull(role, "role");
        this.id = id;
        this.displayName = displayName;
        this.email = email;
        this.enabled = enabled;
        this.locked = locked;
        this.lastLoginAt = lastLoginAt;
    }

    /** Reconstitutes a persisted user. */
    public static User rehydrate(
            Long id,
            Username username,
            HashedPassword password,
            String displayName,
            String email,
            Role role,
            boolean enabled,
            boolean locked,
            Instant lastLoginAt) {
        if (id == null) {
            throw new ValidationException("Persisted user requires an id");
        }
        return new User(
                id, username, password, displayName, email, role, enabled, locked, lastLoginAt);
    }

    /** Provisions a new, enabled, unlocked user. */
    public static User provision(
            Username username,
            HashedPassword password,
            String displayName,
            String email,
            Role role) {
        return new User(null, username, password, displayName, email, role, true, false, null);
    }

    /** Replaces the stored password hash (caller re-hashes plaintext first). */
    public void changePassword(HashedPassword newPassword) {
        this.password = Objects.requireNonNull(newPassword, "newPassword");
    }

    /** Assigns a different role (RBAC re-grant). */
    public void assignRole(Role newRole) {
        this.role = Objects.requireNonNull(newRole, "newRole");
    }

    public void enable() {
        this.enabled = true;
    }

    public void disable() {
        this.enabled = false;
    }

    public void lock() {
        this.locked = true;
    }

    public void unlock() {
        this.locked = false;
    }

    public void updateProfile(String displayName, String email) {
        this.displayName = displayName;
        this.email = email;
    }

    /** Records a successful authentication timestamp. */
    public void recordLogin(Instant when) {
        this.lastLoginAt = Objects.requireNonNull(when, "when");
    }

    /** Whether this account may currently authenticate. */
    public boolean canAuthenticate() {
        return enabled && !locked;
    }

    /** Effective permission codes = the assigned role's permissions. */
    public Set<PermissionCode> effectivePermissions() {
        return role.permissionCodes();
    }

    public Long id() {
        return id;
    }

    public Username username() {
        return username;
    }

    public HashedPassword password() {
        return password;
    }

    public String displayName() {
        return displayName;
    }

    public String email() {
        return email;
    }

    public Role role() {
        return role;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public boolean isLocked() {
        return locked;
    }

    public Instant lastLoginAt() {
        return lastLoginAt;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        return other instanceof User that && username.equals(that.username);
    }

    @Override
    public int hashCode() {
        return username.hashCode();
    }

    @Override
    public String toString() {
        return "User[" + username + "]";
    }
}
