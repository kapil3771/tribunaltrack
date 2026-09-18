package com.tribunaltrack.audit.app;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import com.tribunaltrack.audit.api.dto.AuditPageResponse;
import com.tribunaltrack.audit.api.dto.AuditSearchRequest;
import com.tribunaltrack.audit.domain.model.AuditLog;
import com.tribunaltrack.audit.domain.repository.AuditLogRepository;
import com.tribunaltrack.audit.domain.repository.AuditSearchCriteria;
import com.tribunaltrack.audit.domain.vo.AuditOutcome;
import com.tribunaltrack.audit.domain.vo.AuditSubject;
import com.tribunaltrack.shared.exception.ValidationException;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class AuditQueryServiceTest {

 private final AuditLogRepository logs = mock(AuditLogRepository.class);
 private final AuditQueryService service = new AuditQueryService(logs);

 private static AuditLog entry() {
  return AuditLog.unsealed(new AuditSubject("cases", "1"), "CASE_REGISTERED", AuditOutcome.SUCCESS, 7L,
    Instant.parse("2026-09-18T10:00:00Z"), null, null, null, null)
    .withChainPosition(null, Instant.parse("2026-09-18T10:00:00Z"))
    .sealedWith("a".repeat(64));
 }

 @Test void returnsMappedPageAndTotals() {
  when(logs.search(any(), eq(0), eq(20))).thenReturn(List.of(entry()));
  when(logs.count(any())).thenReturn(21L);
  AuditPageResponse response = service.search(
    new AuditSearchRequest(null, null, null, null, null, null, null, 0, 20));
  assertEquals(1, response.content().size());
  assertEquals(21L, response.totalElements());
  assertEquals(2, response.totalPages());
  assertEquals("CASE_REGISTERED", response.content().get(0).action());
 }

 @Test void passesJustifiedFiltersAndBlankValuesAsNull() {
  when(logs.search(any(), eq(1), eq(5))).thenReturn(List.of());
  when(logs.count(any())).thenReturn(0L);
  service.search(new AuditSearchRequest(7L, "cases", "  ", "CASE_REGISTERED", "FAILURE", Instant.EPOCH,
    Instant.parse("2026-09-19T00:00:00Z"), 1, 5));
  ArgumentCaptor<AuditSearchCriteria> criteria = ArgumentCaptor.forClass(AuditSearchCriteria.class);
  verify(logs).search(criteria.capture(), eq(1), eq(5));
  assertEquals(7L, criteria.getValue().userId());
  assertEquals("cases", criteria.getValue().tableName());
  assertNull(criteria.getValue().recordId());
  assertEquals(AuditOutcome.FAILURE, criteria.getValue().outcome());
  assertEquals(Instant.EPOCH, criteria.getValue().from());
 }

 @Test void rejectsUnknownOutcome() {
  assertThrows(ValidationException.class, () -> service.search(
    new AuditSearchRequest(null, null, null, null, "NOT_AN_OUTCOME", null, null, 0, 20)));
 }
}
