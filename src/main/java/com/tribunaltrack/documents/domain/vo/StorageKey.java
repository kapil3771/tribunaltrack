package com.tribunaltrack.documents.domain.vo;

import com.tribunaltrack.shared.exception.ValidationException;

public record StorageKey(String value) {
    public StorageKey {
        if (value == null || value.isBlank() || value.startsWith("/") || value.contains("..")) {
            throw new ValidationException("Invalid object storage key");
        }
    }
}
