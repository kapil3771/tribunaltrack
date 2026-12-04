package com.tribunaltrack.identity.api;

import com.tribunaltrack.identity.api.dto.CreateUserRequest;
import com.tribunaltrack.identity.api.dto.PatchUserRequest;
import com.tribunaltrack.identity.api.dto.ResetPasswordRequest;
import com.tribunaltrack.identity.api.dto.UpdateUserRequest;
import com.tribunaltrack.identity.api.dto.UserResponse;
import com.tribunaltrack.identity.app.UserAdminService;
import com.tribunaltrack.identity.domain.model.User;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * User administration endpoints (Blueprint §7 {@code Users: GET POST PUT PATCH
 * DELETE}). Every method is guarded by a permission-code authority
 * ({@code @PreAuthorize}) per §9 (RBAC on every endpoint). Controllers hold no
 * business logic.
 */
@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    private final UserAdminService userAdminService;

    public UserController(UserAdminService userAdminService) {
        this.userAdminService = userAdminService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('USER_READ')")
    public List<UserResponse> list() {
        return userAdminService.listUsers().stream().map(UserResponse::from).toList();
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('USER_READ')")
    public UserResponse get(@PathVariable Long id) {
        return UserResponse.from(userAdminService.getUser(id));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('USER_CREATE')")
    public ResponseEntity<UserResponse> create(@Valid @RequestBody CreateUserRequest request) {
        User created = userAdminService.provision(
                request.username(),
                request.password(),
                request.displayName(),
                request.email(),
                request.role());
        return ResponseEntity.created(URI.create("/api/v1/users/" + created.id()))
                .body(UserResponse.from(created));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('USER_UPDATE')")
    public UserResponse update(
            @PathVariable Long id, @Valid @RequestBody UpdateUserRequest request) {
        return UserResponse.from(
                userAdminService.updateProfile(id, request.displayName(), request.email()));
    }

    @PatchMapping("/{id}")
    @PreAuthorize("hasAuthority('USER_UPDATE')")
    public UserResponse patch(@PathVariable Long id, @RequestBody PatchUserRequest request) {
        User user = userAdminService.getUser(id);
        if (request.role() != null) {
            user = userAdminService.assignRole(id, request.role());
        }
        if (request.enabled() != null) {
            user = userAdminService.setEnabled(id, request.enabled());
        }
        if (request.locked() != null) {
            user = userAdminService.setLocked(id, request.locked());
        }
        return UserResponse.from(user);
    }

    @PatchMapping("/{id}/password")
    @PreAuthorize("hasAuthority('USER_UPDATE')")
    public ResponseEntity<Void> resetPassword(
            @PathVariable Long id, @Valid @RequestBody ResetPasswordRequest request) {
        userAdminService.resetPassword(id, request.newPassword());
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('USER_DELETE')")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        userAdminService.deleteUser(id);
        return ResponseEntity.noContent().build();
    }
}
