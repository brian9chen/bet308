package oogasalad.model.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
}
