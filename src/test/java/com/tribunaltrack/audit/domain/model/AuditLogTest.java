package com.tribunaltrack.audit.domain.model;

import static org.junit.jupiter.api.Assertions.*;
import com.tribunaltrack.audit.domain.vo.AuditOutcome;
import com.tribunaltrack.audit.domain.vo.AuditSubject;
import com.tribunaltrack.shared.exception.ValidationException;
import java.lang.reflect.Method;
import java.time.Instant;
import java.util.Arrays;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AuditLogTest {

 private static final AuditSubject SUBJECT = new AuditSubject("cases", "42");
 private static final Instant NOW = Instant.parse("2026-09-18T10:00:00Z");

 private AuditLog unsealed() {
  return AuditLog.unsealed(SUBJECT, "CASE_REGISTERED", AuditOutcome.SUCCESS, 7L, NOW, null, null, null, null);
 }

 @Test void unsealedRecordIsUnhashedAndGenesis() {
  AuditLog log = unsealed();
  assertNotNull(log.id());
  assertNull(log.hash());
  assertNull(log.previousHash());
  assertTrue(log.isGenesis());
 }

 @Test void rejectsMissingCoreFields() {
  assertThrows(ValidationException.class,
    () -> AuditLog.unsealed(null, "CASE_REGISTERED", AuditOutcome.SUCCESS, 7L, NOW, null, null, null, null));
  assertThrows(ValidationException.class,
    () -> AuditLog.unsealed(SUBJECT, " ", AuditOutcome.SUCCESS, 7L, NOW, null, null, null, null));
  assertThrows(ValidationException.class,
    () -> AuditLog.unsealed(SUBJECT, "CASE_REGISTERED", null, 7L, NOW, null, null, null, null));
  assertThrows(ValidationException.class,
    () -> AuditLog.unsealed(SUBJECT, "CASE_REGISTERED", AuditOutcome.SUCCESS, 7L, null, null, null, null, null));
 }

 @Test void rejectsMalformedHashes() {
  assertThrows(ValidationException.class,
    () -> new AuditLog(UUID.randomUUID(), 7L, NOW, SUBJECT, "CASE_REGISTERED", AuditOutcome.SUCCESS, null, null, null,
      null, "not-a-hash", "0".repeat(64)));
  assertThrows(ValidationException.class,
    () -> new AuditLog(UUID.randomUUID(), 7L, NOW, SUBJECT, "CASE_REGISTERED", AuditOutcome.SUCCESS, null, null, null,
      null, null, "UPPERCASE".repeat(8)));
 }

 @Test void chainPositioningAndSealingAreCopyOperations() {
  AuditLog positioned = unsealed().withChainPosition("a".repeat(64), NOW.plusNanos(1));
  AuditLog sealed = positioned.sealedWith("b".repeat(64));
  assertNull(unsealed().hash());
  assertEquals("a".repeat(64), sealed.previousHash());
  assertEquals("b".repeat(64), sealed.hash());
  assertFalse(sealed.isGenesis());
 }

 @Test void exposesNoUpdateOrDeleteApi() {
  boolean mutatesPersistedRows = Arrays.stream(AuditLog.class.getDeclaredMethods())
    .map(Method::getName)
    .map(String::toLowerCase)
    .anyMatch(name -> name.contains("update") || name.contains("delete") || name.contains("remove"));
  assertFalse(mutatesPersistedRows, "AuditLog must remain append-only");
 }
}
