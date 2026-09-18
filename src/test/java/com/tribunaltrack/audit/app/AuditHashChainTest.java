package com.tribunaltrack.audit.app;

import static org.junit.jupiter.api.Assertions.*;
import com.tribunaltrack.audit.domain.model.AuditLog;
import com.tribunaltrack.audit.domain.vo.AuditOutcome;
import com.tribunaltrack.audit.domain.vo.AuditSubject;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AuditHashChainTest {

 private final AuditHashChain chain = new AuditHashChain();
 private static final Instant NOW = Instant.parse("2026-09-18T10:00:00Z");

 private AuditLog entry(String action) {
  return AuditLog.unsealed(new AuditSubject("cases", "42"), action, AuditOutcome.SUCCESS, 7L, NOW, null, null, null,
    null);
 }

 private List<AuditLog> linkedChain(int length) {
  List<AuditLog> chainLogs = new ArrayList<>();
  String previous = null;
  for (int i = 0; i < length; i++) {
   AuditLog sealed = chain.seal(entry("ACTION_" + i).withChainPosition(previous, NOW.plusNanos(i)));
   chainLogs.add(sealed);
   previous = sealed.hash();
  }
  return chainLogs;
 }

 @Test void hashIsDeterministicForIdenticalContent() {
  AuditLog first = AuditLog.unsealed(new AuditSubject("cases", "42"), "CASE_REGISTERED", AuditOutcome.SUCCESS, 7L,
    NOW, null, null, null, null);
  AuditLog sameContent = new AuditLog(first.id(), 7L, NOW, new AuditSubject("cases", "42"), "CASE_REGISTERED",
    AuditOutcome.SUCCESS, null, null, null, null, null, null);
  assertEquals(chain.compute(first), chain.compute(sameContent));
  assertNotEquals(chain.compute(first), chain.compute(entry("OTHER_ACTION").withChainPosition(null, NOW)));
 }

 @Test void genesisRowHasNullPreviousHashAndValidDigest() {
  AuditLog genesis = chain.seal(entry("CASE_REGISTERED"));
  assertTrue(genesis.isGenesis());
  assertNotNull(genesis.hash());
  assertTrue(genesis.hash().matches("^[a-f0-9]{64}$"));
  assertEquals(chain.compute(genesis), genesis.hash());
 }

 @Test void verifiesALinkedChain() {
  assertTrue(chain.verify(linkedChain(3)));
 }

 @Test void detectsTamperedContent() {
  List<AuditLog> chainLogs = linkedChain(3);
  AuditLog tampered = chainLogs.get(1);
  chainLogs.set(1, new AuditLog(tampered.id(), tampered.userId(), tampered.timestamp(), tampered.subject(),
    "TAMPERED", tampered.outcome(), null, null, null, null, tampered.previousHash(), tampered.hash()));
  assertFalse(chain.verify(chainLogs));
 }

 @Test void detectsBrokenLink() {
  List<AuditLog> chainLogs = linkedChain(3);
  AuditLog second = chainLogs.get(1);
  chainLogs.set(1, second.withChainPosition("c".repeat(64), second.timestamp()));
  assertFalse(chain.verify(chainLogs));
 }

 @Test void everyContentFieldParticipatesInTheDigest() {
  AuditLog base = AuditLog.unsealed(new AuditSubject("cases", "42"), "A", AuditOutcome.SUCCESS, 7L, NOW, null, null,
    null, null);
  String baseline = chain.compute(base);
  assertNotEquals(baseline, chain.compute(new AuditLog(base.id(), null, base.timestamp(), base.subject(), base.action(),
    base.outcome(), null, null, null, null, null, null)));
  assertNotEquals(baseline, chain.compute(new AuditLog(base.id(), base.userId(), base.timestamp(),
    new AuditSubject("cases", "43"), base.action(), base.outcome(), null, null, null, null, null, null)));
  assertNotEquals(baseline, chain.compute(new AuditLog(base.id(), base.userId(), base.timestamp(), base.subject(),
    base.action(), AuditOutcome.FAILURE, null, null, null, null, null, null)));
  assertNotEquals(baseline, chain.compute(new AuditLog(base.id(), base.userId(), base.timestamp(), base.subject(),
    base.action(), base.outcome(), "{\"a\":1}", null, null, null, null, null)));
  assertNotEquals(baseline, chain.compute(new AuditLog(base.id(), base.userId(), base.timestamp(), base.subject(),
    base.action(), base.outcome(), null, null, "CODE", "detail", null, null)));
  assertNotEquals(baseline, chain.compute(new AuditLog(base.id(), base.userId(), base.timestamp(), base.subject(),
    base.action(), base.outcome(), null, null, null, null, "d".repeat(64), null)));
 }
}
