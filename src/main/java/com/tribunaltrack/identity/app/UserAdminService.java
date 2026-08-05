package com.tribunaltrack.identity.app;

import com.tribunaltrack.identity.domain.event.UserProvisionedEvent;
import com.tribunaltrack.identity.domain.model.Role;
import com.tribunaltrack.identity.domain.model.User;
import com.tribunaltrack.identity.domain.repository.RoleRepository;
import com.tribunaltrack.identity.domain.repository.UserRepository;
import com.tribunaltrack.identity.domain.service.PasswordHasher;
import com.tribunaltrack.identity.domain.vo.RoleName;
import com.tribunaltrack.identity.domain.vo.Username;
import com.tribunaltrack.shared.exception.ResourceNotFoundException;
import com.tribunaltrack.shared.exception.ValidationException;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * User provisioning and administration (Blueprint §6 Identity
 * {@code UserAdminService}: provisioning). Hashes plaintext at the boundary,
 * enforces username uniqueness and role existence, and exposes status/role/
 * password mutations. Revokes tokens where a change affects the ability to
 * authenticate.
 */
@Service
public class UserAdminService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordHasher passwordHasher;
    private final TokenService tokenService;
    private final ApplicationEventPublisher events;

    public UserAdminService(
            UserRepository userRepository,
            RoleRepository roleRepository,
            PasswordHasher passwordHasher,
            TokenService tokenService,
            ApplicationEventPublisher events) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordHasher = passwordHasher;
        this.tokenService = tokenService;
        this.events = events;
    }

    /** Provisions a new, enabled user with a hashed password and an existing role. */
    @Transactional
    public User provision(
            String rawUsername,
            String rawPassword,
            String displayName,
            String email,
            String roleName) {

        Username username = Username.of(rawUsername);
        if (userRepository.existsByUsername(username)) {
            throw new ValidationException("Username " + username + " is already taken");
        }
        if (rawPassword == null || rawPassword.isBlank()) {
            throw new ValidationException("Password must not be blank");
        }
        Role role = requireRole(roleName);

        User user = User.provision(
                username, passwordHasher.hash(rawPassword), displayName, email, role);
        User saved = userRepository.save(user);
        events.publishEvent(
                new UserProvisionedEvent(saved.id(), saved.username().value(), roleName));
        return saved;
    }

    @Transactional(readOnly = true)
    public List<User> listUsers() {
        return userRepository.findAll();
    }

    @Transactional(readOnly = true)
    public User getUser(Long id) {
        return userRepository
                .findById(id)
                .orElseThrow(() -> ResourceNotFoundException.of("User", id));
    }

    /** Updates profile fields (display name, email). */
    @Transactional
    public User updateProfile(Long id, String displayName, String email) {
        User user = getUser(id);
        user.updateProfile(displayName, email);
        return userRepository.save(user);
    }

    /** Reassigns the user's role (RBAC re-grant). */
    @Transactional
    public User assignRole(Long id, String roleName) {
        User user = getUser(id);
        user.assignRole(requireRole(roleName));
        return userRepository.save(user);
    }

    /** Enables or disables an account; disabling revokes active refresh tokens. */
    @Transactional
    public User setEnabled(Long id, boolean enabled) {
        User user = getUser(id);
        if (enabled) {
            user.enable();
        } else {
            user.disable();
            tokenService.revokeAllForUser(id);
        }
        return userRepository.save(user);
    }

    /** Locks or unlocks an account; locking revokes active refresh tokens. */
    @Transactional
    public User setLocked(Long id, boolean locked) {
        User user = getUser(id);
        if (locked) {
            user.lock();
            tokenService.revokeAllForUser(id);
        } else {
            user.unlock();
        }
        return userRepository.save(user);
    }

    /** Resets the user's password and revokes active refresh tokens. */
    @Transactional
    public void resetPassword(Long id, String rawNewPassword) {
        if (rawNewPassword == null || rawNewPassword.isBlank()) {
            throw new ValidationException("Password must not be blank");
        }
        User user = getUser(id);
        user.changePassword(passwordHasher.hash(rawNewPassword));
        userRepository.save(user);
        tokenService.revokeAllForUser(id);
    }

    /** Deletes a user and revokes any tokens. */
    @Transactional
    public void deleteUser(Long id) {
        User user = getUser(id);
        tokenService.revokeAllForUser(id);
        userRepository.deleteById(user.id());
    }

    private Role requireRole(String roleName) {
        RoleName name = RoleName.of(roleName);
        return roleRepository
                .findByName(name)
                .orElseThrow(() -> ResourceNotFoundException.of("Role", name));
    }
}
