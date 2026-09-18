package com.tribunaltrack.audit.app;

import com.tribunaltrack.audit.domain.vo.AuditSubject;
import com.tribunaltrack.shared.exception.TribunalTrackException;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Maps a failed controller invocation to an audit capture command (Blueprint §13:
 * all failures audited). Kept free of AOP types so it is unit-testable; the
 * aspect extracts the raw invocation facts.
 *
 * <p>Values are technical derivations, documented as such: the action is
 * {@code <Controller>.<method>}, the subject table is the controller name, and
 * the record id is the first simple (Long/String/UUID/Integer) argument when one
 * exists. Application exceptions contribute their RFC 7807 title as the error
 * code and their message as the detail; unexpected exceptions record only the
 * exception type and a generic message so internals are never leaked into the
 * audit trail.
 */
@Component
public class AuditFailureMapper {

    private static final int MAX_SUBJECT_LENGTH = 120;
    private static final int MAX_ERROR_MESSAGE = 500;
    private static final String UNKNOWN_RECORD = "unknown";

    public AuditRecordRequest map(String controllerSimpleName, String methodName, Object[] arguments,
            Throwable failure) {
        String action = truncate(controllerSimpleName + "." + methodName, MAX_SUBJECT_LENGTH);
        AuditSubject subject = new AuditSubject(truncate(controllerSimpleName, MAX_SUBJECT_LENGTH), recordId(arguments));
        return AuditRecordRequest.failure(action, subject, null, errorCode(failure), errorMessage(failure));
    }

    private static String recordId(Object[] arguments) {
        if (arguments != null) {
            for (Object argument : arguments) {
                if (argument instanceof Long || argument instanceof String || argument instanceof UUID
                        || argument instanceof Integer) {
                    return truncate(String.valueOf(argument), MAX_SUBJECT_LENGTH);
                }
            }
        }
        return UNKNOWN_RECORD;
    }

    private static String errorCode(Throwable failure) {
        if (failure instanceof TribunalTrackException applicationFailure) {
            return truncate(applicationFailure.title().toUpperCase().replaceAll("[^A-Z0-9]+", "_"),
                    MAX_SUBJECT_LENGTH);
        }
        return truncate(failure.getClass().getSimpleName(), MAX_SUBJECT_LENGTH);
    }

    private static String errorMessage(Throwable failure) {
        if (failure instanceof TribunalTrackException applicationFailure && applicationFailure.getMessage() != null) {
            return truncate(applicationFailure.getMessage(), MAX_ERROR_MESSAGE);
        }
        return "Unhandled application failure";
    }

    private static String truncate(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }
}
