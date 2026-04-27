package oogasalad.model.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

/**
 * @author Brian Chen
 */
class ActionEntryTest {

  @Test
  void actionEntry_NullFieldArguments_ThrowNullPointer() {
    assertThrows(NullPointerException.class,
        () -> new ActionEntry(null, "x", OptionalInt.empty(), "p", 0));
    assertThrows(NullPointerException.class,
        () -> new ActionEntry("p", null, OptionalInt.empty(), "p", 0));
    assertThrows(NullPointerException.class,
        () -> new ActionEntry("p", "x", null, "p", 0));
    assertThrows(NullPointerException.class,
        () -> new ActionEntry("p", "x", OptionalInt.empty(), null, 0));
  }

  @Test
  void actionEntry_withoutAmount_recordsEmptyOptional() {
    ActionEntry e = new ActionEntry("seat1", "check", OptionalInt.empty(), "flop", 0);
    assertEquals("seat1", e.playerId());
    assertEquals("check", e.action());
    assertFalse(e.amount().isPresent());
    assertEquals("flop", e.phase());
    assertEquals(0, e.sequenceNumber());
  }

  @Test
  void actionEntry_withAmount_preservesOptionalInt() {
    ActionEntry e = new ActionEntry("seat1", "raise", OptionalInt.of(40), "turn", 2);
    assertTrue(e.amount().isPresent());
    assertEquals(40, e.amount().getAsInt());
    assertEquals(2, e.sequenceNumber());
  }
}
