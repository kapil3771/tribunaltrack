package com.tribunaltrack.identity.domain.model;

import com.tribunaltrack.identity.domain.vo.PermissionCode;
import com.tribunaltrack.shared.exception.ValidationException;
import java.util.Objects;

/**
 * Permission aggregate (Blueprint §2 Identity owns {@code Permission}; §4
 * {@code permissions} table, {@code code} unique).
 *
 * <p>A fine-grained authority granted to roles (§9 method-level permission
 * codes). Framework-free; identity is the persistence-assigned {@code id}, but
 * the {@link PermissionCode} is the natural business key.
 */
public final class Permission {

    private final Long id;
    private final PermissionCode code;
    private final String description;

    private Permission(Long id, PermissionCode code, String description) {
        this.code = Objects.requireNonNull(code, "code");
        this.id = id;
        this.description = description;
    }

    /** Reconstitutes a persisted permission. */
    public static Permission rehydrate(Long id, PermissionCode code, String description) {
        if (id == null) {
            throw new ValidationException("Persisted permission requires an id");
        }
        return new Permission(id, code, description);
    }

    /** Creates a new, not-yet-persisted permission. */
    public static Permission create(PermissionCode code, String description) {
        return new Permission(null, code, description);
    }

    public Long id() {
        return id;
    }

    public PermissionCode code() {
        return code;
    }

    public String description() {
        return description;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        return other instanceof Permission that && code.equals(that.code);
    }

    @Override
    public int hashCode() {
        return code.hashCode();
    }

    @Override
    public String toString() {
        return "Permission[" + code + "]";
    }
}
