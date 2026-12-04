package com.tribunaltrack.identity.api.dto;

import jakarta.validation.constraints.Email;

/** Editable profile fields (Blueprint §7 Users PUT). */
public record UpdateUserRequest(
        String displayName, @Email(message = "email must be well-formed") String email) {
}
