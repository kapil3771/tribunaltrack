package com.tribunaltrack.audit.app;

import static org.junit.jupiter.api.Assertions.*;
import com.tribunaltrack.audit.domain.vo.AuditOutcome;
import com.tribunaltrack.shared.exception.ValidationException;
import org.junit.jupiter.api.Test;

class AuditFailureMapperTest {

 private final AuditFailureMapper mapper = new AuditFailureMapper();

 @Test void mapsApplicationExceptionToTitleCodeAndDetail() {
  AuditRecordRequest request = mapper.map("DocumentController", "download",
    new Object[] { 42L, 1 }, new ValidationException("bad input"));
  assertEquals("DocumentController.download", request.action());
  assertEquals("DocumentController", request.subject().tableName());
  assertEquals("42", request.subject().recordId());
  assertEquals(AuditOutcome.FAILURE, request.outcome());
  assertEquals("VALIDATION_FAILED", request.errorCode());
  assertEquals("bad input", request.errorMessage());
  assertNull(request.userId());
 }

 @Test void doesNotLeakInternalsForUnexpectedExceptions() {
  AuditRecordRequest request = mapper.map("CaseController", "get", new Object[] { "abc" },
    new IllegalStateException("jdbc password=secret leaked detail"));
  assertEquals("IllegalStateException", request.errorCode());
  assertEquals("Unhandled application failure", request.errorMessage());
  assertEquals("abc", request.subject().recordId());
 }

 @Test void fallsBackWhenNoSimpleRecordIdentifierIsPresent() {
  AuditRecordRequest request = mapper.map("FooController", "bar", new Object[] { new Object() },
    new ValidationException("bad"));
  assertEquals("unknown", request.subject().recordId());
 }

 @Test void truncatesOverlongErrorMessages() {
  String longMessage = "x".repeat(800);
  AuditRecordRequest request = mapper.map("FooController", "bar", new Object[0], new ValidationException(longMessage));
  assertEquals(500, request.errorMessage().length());
 }
}
