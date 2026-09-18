package com.tribunaltrack.audit.app;

import com.tribunaltrack.audit.api.AuditQueryApi;
import com.tribunaltrack.audit.api.dto.AuditEntryResponse;
import com.tribunaltrack.audit.api.dto.AuditPageResponse;
import com.tribunaltrack.audit.api.dto.AuditSearchRequest;
import com.tribunaltrack.audit.domain.repository.AuditLogRepository;
import com.tribunaltrack.audit.domain.repository.AuditSearchCriteria;
import com.tribunaltrack.audit.domain.vo.AuditOutcome;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Read-only query service backing {@link AuditQueryApi} (Blueprint §6/§7). */
@Service
public class AuditQueryService implements AuditQueryApi {

    private final AuditLogRepository logs;

    public AuditQueryService(AuditLogRepository logs) {
        this.logs = logs;
    }

    @Override
    @Transactional(readOnly = true)
    public AuditPageResponse search(AuditSearchRequest request) {
        AuditSearchCriteria criteria = new AuditSearchCriteria(request.userId(), blankToNull(request.tableName()),
                blankToNull(request.recordId()), blankToNull(request.action()),
                request.outcome() == null ? null : AuditOutcome.parse(request.outcome()), request.from(),
                request.to());
        List<AuditEntryResponse> content = logs.search(criteria, request.page(), request.size()).stream()
                .map(AuditEntryResponse::from)
                .toList();
        long total = logs.count(criteria);
        int totalPages = (int) Math.ceil((double) total / request.size());
        return new AuditPageResponse(content, request.page(), request.size(), total, totalPages);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
