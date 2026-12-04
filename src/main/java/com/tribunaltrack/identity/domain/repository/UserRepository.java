package com.tribunaltrack.identity.domain.repository;

import com.tribunaltrack.identity.domain.model.User;
import com.tribunaltrack.identity.domain.vo.Username;
import java.util.List;
import java.util.Optional;

/**
 * Repository port for the {@link User} aggregate (Blueprint §14: repository ports
 * live in domain, adapters in infra). Framework-free interface.
 */
public interface UserRepository {

    User save(User user);

    Optional<User> findById(Long id);

    Optional<User> findByUsername(Username username);

    boolean existsByUsername(Username username);

    List<User> findAll();

    void deleteById(Long id);
}
