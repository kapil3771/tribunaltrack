package com.tribunaltrack.audit.api.dto;

import java.util.List;

/** Paged audit trail response; paging is applied by the read adapter. */
public record AuditPageResponse(List<AuditEntryResponse> content, int page, int size, long totalElements,
        int totalPages) {
}
