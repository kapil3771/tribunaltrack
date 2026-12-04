package com.tribunaltrack.audit.app;

import com.tribunaltrack.audit.domain.vo.AuditOutcome;
import com.tribunaltrack.audit.domain.vo.AuditSubject;

/**
 * An audit capture command. {@code userId} is the actor when the source event
 * identifies one; when {@code null} the service falls back to the authenticated
 * principal, and for anonymous failures the row is stored with a null user.
 */
public record AuditRecordRequest(String action, AuditSubject subject, AuditOutcome outcome, Long userId,
        String beforeValueJson, String afterValueJson, String errorCode, String errorMessage) {

    public static AuditRecordRequest success(String action, AuditSubject subject) {
        return new AuditRecordRequest(action, subject, AuditOutcome.SUCCESS, null, null, null, null, null);
    }

    public static AuditRecordRequest successFor(String action, AuditSubject subject, Long userId) {
        return new AuditRecordRequest(action, subject, AuditOutcome.SUCCESS, userId, null, null, null, null);
    }

    public static AuditRecordRequest failure(String action, AuditSubject subject, Long userId, String errorCode,
            String errorMessage) {
        return new AuditRecordRequest(action, subject, AuditOutcome.FAILURE, userId, null, null, errorCode,
                errorMessage);
    }
}
