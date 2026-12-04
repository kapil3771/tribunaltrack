package com.tribunaltrack.audit.app.port;

/**
 * Resolves the acting user for operations whose source event carries no user id.
 * Anonymous requests (for example a failed login) legitimately resolve to
 * {@code null}, which is why {@code audit_logs.user_id} is nullable.
 */
public interface AuditActorProvider {

    Long currentUserId();
}
