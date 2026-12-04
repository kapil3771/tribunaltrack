package com.tribunaltrack.forms.domain.vo;

import com.tribunaltrack.shared.exception.ValidationException;
import java.util.Locale;
import java.util.Set;

/** Statutory Annexure XIII form numbers: Forms I-XX plus VIA. */
public enum FormNumber {
    I, II, III, IV, V, VI, VIA, VII, VIII, IX, X, XI, XII, XIII, XIV, XV, XVI, XVII, XVIII, XIX, XX;

    public static FormNumber from(String value) {
        if (value == null || value.isBlank()) {
            throw new ValidationException("Form number is required");
        }
        try {
            return valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new ValidationException("Unsupported statutory form number: " + value);
        }
    }

    /** Direct submission prerequisites from FORM_INDEX.md. */
    public Set<FormNumber> requiredForms() {
        return switch (this) {
            case I, XIX -> Set.of();
            case II, III, IV, VI, VIII, IX -> Set.of(I);
            case V -> Set.of(I, III, IV);
            case VIA -> Set.of(VI);
            case VII -> Set.of(II, III, IV, V, VI, VIII, IX, X);
            case X -> Set.of(III, IV);
            case XI -> Set.of(VII);
            case XII -> Set.of(VI);
            case XIII, XIV -> Set.of(VII, XI);
            case XV -> Set.of(VII, XI, XIII);
            case XVI -> Set.of(VII, XI, XIV);
            case XVII, XX -> Set.of(I, II, III, IV, V, VI, VII);
            case XVIII -> Set.of();
        };
    }
}
