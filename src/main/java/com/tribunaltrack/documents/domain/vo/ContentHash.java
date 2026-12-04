package com.tribunaltrack.documents.domain.vo;

import com.tribunaltrack.shared.exception.ValidationException;

public record ContentHash(String value) {
    public ContentHash {
        if (value == null || !value.matches("[a-f0-9]{64}")) {
            throw new ValidationException("Content hash must be a lowercase SHA-256 value");
        }
    }
}
