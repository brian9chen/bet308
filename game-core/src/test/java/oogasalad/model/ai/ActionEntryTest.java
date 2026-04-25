package oogasalad.model.ai;

import static org.junit.jupiter.api.Assertions.assertThrows;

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
}
