package oogasalad.model.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CardInstanceTest {

  @Test
  void flip_togglesFaceUp() {
    CardInstance c = new CardInstance("id1", "king_hearts", false);
    assertFalse(c.isFaceUp());
    c.flip();
    assertTrue(c.isFaceUp());
    c.setFaceUp(false);
    assertFalse(c.isFaceUp());
  }

  @Test
  void equals_hashCode_useInstanceIdOnly() {
    CardInstance a = new CardInstance("same", "typeA", true);
    CardInstance b = new CardInstance("same", "typeB", false);
    assertEquals(a, b);
    assertEquals(a.hashCode(), b.hashCode());
    CardInstance other = new CardInstance("other", "typeA", true);
    assertNotEquals(a, other);
  }

  @Test
  void toString_includesTypeIdOrientationMarker() {
    CardInstance up = new CardInstance("i", "wild", true);
    assertTrue(up.toString().contains("wild"));
    assertTrue(up.toString().contains("↑"));
    CardInstance down = new CardInstance("j", "wild", false);
    assertTrue(down.toString().contains("↓"));
  }

  @Test
  void nullConstructorArgs_rejected() {
    assertThrows(NullPointerException.class, () -> new CardInstance(null, "t", true));
    assertThrows(NullPointerException.class, () -> new CardInstance("i", null, true));
  }
}
