package com.tribunaltrack.identity.infra.persistence.mapper;

import com.tribunaltrack.identity.domain.model.RefreshToken;
import com.tribunaltrack.identity.domain.vo.TokenHash;
import com.tribunaltrack.identity.infra.persistence.RefreshTokenJpaEntity;

/**
 * Maps between the {@link RefreshToken} domain aggregate and its
 * {@link RefreshTokenJpaEntity} row representation.
 */
public final class RefreshTokenPersistenceMapper {

    private RefreshTokenPersistenceMapper() {
    }

    public static RefreshToken toDomain(RefreshTokenJpaEntity entity) {
        return RefreshToken.rehydrate(
                entity.getId(),
                entity.getUserId(),
                TokenHash.ofHash(entity.getTokenHash()),
                entity.getIssuedAt(),
                entity.getExpiresAt(),
                entity.isRevoked(),
                entity.getRevokedAt(),
                entity.getReplacedByTokenHash() == null
                        ? null
                        : TokenHash.ofHash(entity.getReplacedByTokenHash()));
    }

    public static RefreshTokenJpaEntity toNewEntity(RefreshToken token) {
        RefreshTokenJpaEntity entity = new RefreshTokenJpaEntity();
        entity.setUserId(token.userId());
        entity.setTokenHash(token.tokenHash().value());
        entity.setIssuedAt(token.issuedAt());
        entity.setExpiresAt(token.expiresAt());
        applyMutableState(token, entity);
        return entity;
    }

    /** Copies revocation/rotation state onto an already-managed entity. */
    public static void applyMutableState(RefreshToken token, RefreshTokenJpaEntity entity) {
        entity.setRevoked(token.isRevoked());
        entity.setRevokedAt(token.revokedAt());
        entity.setReplacedByTokenHash(
                token.replacedByTokenHash() == null ? null : token.replacedByTokenHash().value());
    }
}
