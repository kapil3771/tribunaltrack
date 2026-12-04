package com.tribunaltrack.audit.api;

import com.tribunaltrack.audit.api.dto.AuditPageResponse;
import com.tribunaltrack.audit.api.dto.AuditSearchRequest;
import java.time.Instant;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Read-only audit resource (Blueprint §7: {@code Audit GET (read-only)}).
 *
 * <p>{@code AUDIT_READ} is convention-derived (the {@code CONTEXT_ACTION}
 * pattern used by every other context); the Blueprint names no audit permission
 * code. No write endpoint exists: the trail is append-only and captured
 * internally.
 */
@RestController
@RequestMapping("/api/v1")
public class AuditController {

    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 100;

    private final AuditQueryApi queries;

    public AuditController(AuditQueryApi queries) {
        this.queries = queries;
    }

    @GetMapping("/audit")
    @PreAuthorize("hasAuthority('AUDIT_READ')")
    public AuditPageResponse search(
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) String tableName,
            @RequestParam(required = false) String recordId,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String outcome,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        int boundedSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        int boundedPage = Math.max(page, 0);
        return queries.search(new AuditSearchRequest(userId, tableName, recordId, action, outcome, from, to,
                boundedPage, boundedSize));
    }
}
