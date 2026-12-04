package com.tribunaltrack.caseregistry.infra.persistence.converter;

import com.tribunaltrack.shared.security.pii.AbstractPiiStringConverter;
import com.tribunaltrack.shared.security.pii.PiiContexts;
import jakarta.persistence.Converter;

/** Encrypts the {@code persons} PERSON_AADHAAR column at rest (SEC-001). */
@Converter
public class AadhaarPiiConverter extends AbstractPiiStringConverter {

    @Override
    protected String context() {
        return PiiContexts.PERSON_AADHAAR;
    }
}
