package oogasalad.model.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

/**
 * @author Brian Chen
 */
class ActionEntryTest {

  @Test
  void of_noAmount_toLogString() {
    ActionEntry e = ActionEntry.of("p1", "fold", "preFlop", 0);
    assertEquals("p1 fold", e.toLogString());
    assertTrue(e.amount().isEmpty());
    assertEquals(0, e.sequenceNumber());
  }

  @Test
  void withAmount_toLogString() {
    ActionEntry e = ActionEntry.withAmount("p2", "raise", 120, "flop", 3);
    assertEquals("p2 raise 120", e.toLogString());
    assertEquals(120, e.amount().getAsInt());
    assertEquals("flop", e.phase());
  }

  @Test
  void compactConstructor_rejectsNulls() {
    assertThrows(NullPointerException.class,
        () -> new ActionEntry(null, "x", OptionalInt.empty(), "p", 0));
    assertThrows(NullPointerException.class,
        () -> new ActionEntry("p", null, OptionalInt.empty(), "p", 0));
    assertThrows(NullPointerException.class,
        () -> new ActionEntry("p", "x", null, "p", 0));
    assertThrows(NullPointerException.class,
        () -> new ActionEntry("p", "x", OptionalInt.empty(), null, 0));
  }
}
