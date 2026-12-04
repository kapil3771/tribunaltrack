package com.tribunaltrack.caseregistry.infra.persistence.converter;

import com.tribunaltrack.shared.security.pii.AbstractPiiStringConverter;
import com.tribunaltrack.shared.security.pii.PiiContexts;
import jakarta.persistence.Converter;

/** Encrypts the {@code persons} PERSON_EMAIL column at rest (SEC-001). */
@Converter
public class EmailPiiConverter extends AbstractPiiStringConverter {

    @Override
    protected String context() {
        return PiiContexts.PERSON_EMAIL;
    }
}
