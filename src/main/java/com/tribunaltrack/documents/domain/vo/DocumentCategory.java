package com.tribunaltrack.documents.domain.vo;

import com.tribunaltrack.shared.exception.ValidationException;

public enum DocumentCategory {
    FIR_COPY, SITE_PLAN_IMAGE, MECH_INSP_REPORT, SECTION_173_REPORT,
    MLC, PMR, DRIVING_LICENCE, REGISTRATION_CERTIFICATE, INSURANCE_POLICY,
    VERIFICATION_REPORT, BANK_ACCOUNT_PROOF, INCOME_PROOF, MEDICAL_RECORD,
    PHOTOGRAPH, VIDEO, FORM_PDF, OTHER;

    public static DocumentCategory parse(String value) {
        try {
            return valueOf(value == null ? "" : value.trim().toUpperCase());
        } catch (IllegalArgumentException exception) {
            throw new ValidationException("Unsupported document category: " + value);
        }
    }
}
