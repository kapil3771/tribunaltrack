package com.tribunaltrack.caseregistry.domain.vo;

import com.tribunaltrack.shared.exception.ValidationException;
import java.util.Objects;

/**
 * Contact information value object (Blueprint §3 {@code ContactInfo}). Captures a
 * party's mobile number (DD Driver/Owner "Mobile No.") and optional email. The
 * form leaves format "Not specified"; we enforce a lenient phone shape so obvious
 * garbage is rejected without over-constraining legacy records.
 */
public final class ContactInfo {

    private static final int MAX_PHONE = 20;
    private static final int MAX_EMAIL = 255;

    private final String mobileNumber;
    private final String email;

    private ContactInfo(String mobileNumber, String email) {
        this.mobileNumber = mobileNumber;
        this.email = email;
    }

    /** Both fields are optional; whichever is present is normalised and validated. */
    public static ContactInfo of(String mobileNumber, String email) {
        String phone = normalisePhone(mobileNumber);
        String mail = normaliseEmail(email);
        return new ContactInfo(phone, mail);
    }

    /** Convenience for the common case of a mobile number only. */
    public static ContactInfo ofMobile(String mobileNumber) {
        return of(mobileNumber, null);
    }

    /** An empty contact (no details captured). */
    public static ContactInfo empty() {
        return new ContactInfo(null, null);
    }

    private static String normalisePhone(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.length() > MAX_PHONE) {
            throw new ValidationException("Mobile number must not exceed " + MAX_PHONE + " characters");
        }
        if (!trimmed.matches("^[+0-9()\\-\\s]{6,20}$")) {
            throw new ValidationException("Mobile number contains invalid characters");
        }
        return trimmed;
    }

    private static String normaliseEmail(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.length() > MAX_EMAIL) {
            throw new ValidationException("Email must not exceed " + MAX_EMAIL + " characters");
        }
        if (!trimmed.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
            throw new ValidationException("Email is not a valid address");
        }
        return trimmed;
    }

    public String mobileNumber() {
        return mobileNumber;
    }

    public String email() {
        return email;
    }

    public boolean isEmpty() {
        return mobileNumber == null && email == null;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        return other instanceof ContactInfo that
                && Objects.equals(mobileNumber, that.mobileNumber)
                && Objects.equals(email, that.email);
    }

    @Override
    public int hashCode() {
        return Objects.hash(mobileNumber, email);
    }

    @Override
    public String toString() {
        return "ContactInfo[mobile=" + mobileNumber + ", email=" + email + "]";
    }
}
