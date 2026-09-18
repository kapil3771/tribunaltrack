package com.tribunaltrack.audit.app;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import com.tribunaltrack.audit.app.port.AuditActorProvider;
import com.tribunaltrack.audit.app.support.InMemoryAuditLogRepository;
import com.tribunaltrack.audit.domain.model.AuditLog;
import com.tribunaltrack.audit.domain.vo.AuditOutcome;
import com.tribunaltrack.audit.domain.vo.AuditSubject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AuditServiceTest {

 private InMemoryAuditLogRepository logs;
 private AuditActorProvider actors;
 private AuditService service;

 @BeforeEach void setUp() {
  logs = new InMemoryAuditLogRepository(new AuditHashChain());
  actors = mock(AuditActorProvider.class);
  service = new AuditService(logs, new AuditHashChain(), actors);
 }

 @Test void successCaptureUsesAuthenticatedActorWhenRequestHasNone() {
  when(actors.currentUserId()).thenReturn(7L);
  AuditLog stored = service.record(AuditRecordRequest.success("CASE_REGISTERED", new AuditSubject("cases", "42")));
  assertEquals(7L, stored.userId());
  assertEquals(AuditOutcome.SUCCESS, stored.outcome());
  assertEquals("cases", stored.subject().tableName());
 }

 @Test void eventSuppliedActorTakesPrecedenceOverSecurityContext() {
  AuditLog stored = service.record(
    AuditRecordRequest.successFor("USER_AUTHENTICATED", new AuditSubject("users", "9"), 9L));
  assertEquals(9L, stored.userId());
  verifyNoInteractions(actors);
 }

 @Test void anonymousFailureIsStoredWithNullActor() {
  when(actors.currentUserId()).thenReturn(null);
  AuditLog stored = service.record(AuditRecordRequest.failure("AUTHENTICATION_FAILED",
    new AuditSubject("users", "someone"), null, "AUTHENTICATION_FAILED", "bad password"));
  assertEquals(AuditOutcome.FAILURE, stored.outcome());
  assertNull(stored.userId());
  assertEquals("AUTHENTICATION_FAILED", stored.errorCode());
  assertEquals("bad password", stored.errorMessage());
 }

 @Test void sequentialAppendsFormALinkedChain() {
  AuditLog first = service.record(AuditRecordRequest.success("CASE_REGISTERED", new AuditSubject("cases", "1")));
  AuditLog second = service.record(AuditRecordRequest.success("FORM_SUBMITTED", new AuditSubject("form_submissions", "2")));
  assertNull(first.previousHash());
  assertEquals(first.hash(), second.previousHash());
  assertTrue(second.timestamp().isAfter(first.timestamp()));
  assertTrue(service.verifyChain());
 }

 @Test void concurrentCapturesProduceASingleIntactChain() throws Exception {
  when(actors.currentUserId()).thenReturn(7L);
  int writers = 24;
  var pool = java.util.concurrent.Executors.newFixedThreadPool(8);
  try {
   var tasks = new java.util.ArrayList<java.util.concurrent.Callable<AuditLog>>();
   for (int i = 0; i < writers; i++) {
    int index = i;
    tasks.add(() -> service.record(
      AuditRecordRequest.success("ACTION_" + index, new AuditSubject("cases", String.valueOf(index)))));
   }
   var captured = pool.invokeAll(tasks);
   for (var future : captured) {
    assertNotNull(future.get().hash());
   }
  } finally {
   pool.shutdownNow();
  }
  // Every writer is serialized through the append port, so the resulting trail
  // is one unbroken chain with exactly one genesis link.
  var trail = logs.findAllOrdered();
  assertEquals(writers, trail.size());
  assertTrue(service.verifyChain());
  assertEquals(1, trail.stream().filter(AuditLog::isGenesis).count());
  assertEquals(writers, trail.stream().map(AuditLog::hash).distinct().count());
 }
}
