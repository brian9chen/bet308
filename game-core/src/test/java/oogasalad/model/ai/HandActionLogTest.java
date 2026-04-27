package oogasalad.model.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * @author Brian Chen
 */
class HandActionLogTest {

  @Test
  void recordAndClear_SequentialEntries_ResequenceFromZeroAfterClear() {
    HandActionLog log = new HandActionLog();
    assertTrue(log.isEmpty());
    log.record("a", "fold", "preFlop");
    log.record("b", "call", 20, "preFlop");
    assertEquals(2, log.size());
    assertEquals(0, log.entries().getFirst().sequenceNumber());
    assertEquals(1, log.entries().get(1).sequenceNumber());
    log.clear();
    assertTrue(log.isEmpty());
    log.record("c", "check", "flop");
    assertEquals(0, log.entries().getFirst().sequenceNumber());
  }

  @Test
  void entries_AlwaysUnmodifiable_ThrowsOnClear() {
    HandActionLog log = new HandActionLog();
    log.record("p", "x", "ph");
    assertThrows(UnsupportedOperationException.class, () -> log.entries().clear());
  }

  @Test
  void record_NullIdActionOrPhase_ThrowsNullPointer() {
    HandActionLog log = new HandActionLog();
    assertThrows(NullPointerException.class, () -> log.record(null, "a", "p"));
    assertThrows(NullPointerException.class, () -> log.record("p", null, "ph"));
    assertThrows(NullPointerException.class, () -> log.record("p", "a", null));
    assertThrows(NullPointerException.class, () -> log.record(null, "a", 1, "p"));
  }

  @Test
  void size_and_isEmpty_trackEntries() {
    HandActionLog log = new HandActionLog();
    assertEquals(0, log.size());
    assertTrue(log.isEmpty());
    log.record("a", "bet", 10, "preFlop");
    assertEquals(1, log.size());
    assertFalse(log.isEmpty());
    log.record("b", "fold", "preFlop");
    assertEquals(2, log.size());
    log.clear();
    assertTrue(log.isEmpty());
    assertEquals(0, log.size());
  }

  @Test
  void record_withoutAmount_hasEmptyOptional() {
    HandActionLog log = new HandActionLog();
    log.record("p", "check", "flop");
    assertTrue(log.entries().getFirst().amount().isEmpty());
  }

  @Test
  void clear_resetsSequenceEvenAfterManyEntries() {
    HandActionLog log = new HandActionLog();
    for (int i = 0; i < 5; i++) {
      log.record("p", "x", "ph");
    }
    assertEquals(4, log.entries().getLast().sequenceNumber());
    log.clear();
    log.record("q", "y", "ph");
    assertEquals(0, log.entries().getFirst().sequenceNumber());
  }

  @Test
  void record_withAmount_preservesOptionalInEntry() {
    HandActionLog log = new HandActionLog();
    log.record("p1", "raise", 25, "flop");
    ActionEntry e = log.entries().getFirst();
    assertEquals("p1", e.playerId());
    assertEquals("raise", e.action());
    assertTrue(e.amount().isPresent());
    assertEquals(25, e.amount().getAsInt());
    assertEquals("flop", e.phase());
  }
}
