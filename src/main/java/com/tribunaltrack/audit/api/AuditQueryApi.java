package com.tribunaltrack.audit.api;

import com.tribunaltrack.audit.api.dto.AuditPageResponse;
import com.tribunaltrack.audit.api.dto.AuditSearchRequest;

/**
 * Read-only audit query surface (Blueprint §2: {@code AuditQueryApi}, read-only).
 * Implemented by the application layer; there is no write operation because the
 * trail is append-only and internal.
 */
public interface AuditQueryApi {

    AuditPageResponse search(AuditSearchRequest request);
}
