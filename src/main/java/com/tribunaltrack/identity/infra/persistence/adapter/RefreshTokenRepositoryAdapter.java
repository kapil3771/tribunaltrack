package com.tribunaltrack.identity.infra.persistence.adapter;

import com.tribunaltrack.identity.domain.model.RefreshToken;
import com.tribunaltrack.identity.domain.repository.RefreshTokenRepository;
import com.tribunaltrack.identity.domain.vo.TokenHash;
import com.tribunaltrack.identity.infra.persistence.RefreshTokenJpaEntity;
import com.tribunaltrack.identity.infra.persistence.RefreshTokenJpaRepository;
import com.tribunaltrack.identity.infra.persistence.mapper.RefreshTokenPersistenceMapper;
import java.time.Instant;
import java.util.Optional;
import org.springframework.stereotype.Repository;

/**
 * JPA adapter implementing the {@link RefreshTokenRepository} domain port.
 * Persists by natural key ({@code token_hash}) so rotation updates the existing
 * row's revocation/rotation state rather than inserting a duplicate.
 */
@Repository
public class RefreshTokenRepositoryAdapter implements RefreshTokenRepository {

    private final RefreshTokenJpaRepository jpa;

    public RefreshTokenRepositoryAdapter(RefreshTokenJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public RefreshToken save(RefreshToken token) {
        RefreshTokenJpaEntity entity = jpa.findByTokenHash(token.tokenHash().value())
                .map(existing -> {
                    RefreshTokenPersistenceMapper.applyMutableState(token, existing);
                    return existing;
                })
                .orElseGet(() -> RefreshTokenPersistenceMapper.toNewEntity(token));
        return RefreshTokenPersistenceMapper.toDomain(jpa.save(entity));
    }

    @Override
    public Optional<RefreshToken> findByTokenHash(TokenHash tokenHash) {
        return jpa.findByTokenHash(tokenHash.value()).map(RefreshTokenPersistenceMapper::toDomain);
    }

    @Override
    public int revokeAllForUser(Long userId, Instant when) {
        return jpa.revokeAllForUser(userId, when);
    }

    @Override
    public int deleteExpired(Instant cutoff) {
        return jpa.deleteExpired(cutoff);
    }
}
