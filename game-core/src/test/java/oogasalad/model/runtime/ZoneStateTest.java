package oogasalad.model.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.Random;
import org.junit.jupiter.api.Test;

class ZoneStateTest {

  @Test
  void zoneId_andSizeTrackAdds() {
    ZoneState z = new ZoneState("draw");
    assertEquals("draw", z.zoneId());
    assertEquals(0, z.size());
    CardInstance a = new CardInstance("i1", "ace", true);
    z.addToTop(a);
    assertEquals(1, z.size());
    z.addToBottom(new CardInstance("i0", "two", false));
    assertEquals(2, z.size());
    assertSame(a, z.get(1));
  }

  @Test
  void drawFromTop_removesLastAdded() {
    ZoneState z = new ZoneState("z");
    CardInstance first = new CardInstance("c1", "t1", true);
    CardInstance second = new CardInstance("c2", "t2", true);
    z.addToTop(first);
    z.addToTop(second);
    assertSame(second, z.drawFromTop());
    assertSame(first, z.peekTop());
  }

  @Test
  void drawFromBottom_removesOldest() {
    ZoneState z = new ZoneState("z");
    z.addToTop(new CardInstance("c1", "t1", true));
    z.addToTop(new CardInstance("c2", "t2", true));
    assertEquals("c1", z.drawFromBottom().instanceId());
    assertEquals(1, z.size());
  }

  @Test
  void drawRandom_usesSuppliedRandomIndex() {
    ZoneState z = new ZoneState("z");
    z.addToTop(new CardInstance("a", "t", true));
    z.addToTop(new CardInstance("b", "t", true));
    z.addToTop(new CardInstance("c", "t", true));
    Random alwaysOne = new Random() {
      @Override
      public int nextInt(int bound) {
        return 1;
      }
    };
    CardInstance drawn = z.drawRandom(alwaysOne);
    assertEquals("b", drawn.instanceId());
    assertEquals(2, z.size());
  }

  @Test
  void emptyZone_drawPeekThrow() {
    ZoneState z = new ZoneState("empty");
    assertThrows(NoSuchElementException.class, z::drawFromTop);
    assertThrows(NoSuchElementException.class, z::drawFromBottom);
    assertThrows(NoSuchElementException.class, () -> z.drawRandom(new Random(1)));
    assertThrows(NoSuchElementException.class, z::peekTop);
  }

  @Test
  void remove_andClear() {
    ZoneState z = new ZoneState("z");
    CardInstance c = new CardInstance("x", "t", true);
    z.addToTop(c);
    assertTrue(z.remove(c));
    assertFalse(z.remove(c));
    z.addToTop(c);
    z.clear();
    assertTrue(z.isEmpty());
  }

  @Test
  void addAll_shuffle_cardsUnmodifiableView() {
    ZoneState z = new ZoneState("z");
    CardInstance c1 = new CardInstance("1", "t", true);
    CardInstance c2 = new CardInstance("2", "t", true);
    z.addAll(List.of(c1, c2));
    assertEquals(2, z.cards().size());
    z.shuffle(new Random(42));
    assertEquals(2, z.size());
  }

  @Test
  void nullZoneId_rejected() {
    assertThrows(NullPointerException.class, () -> new ZoneState(null));
  }

  @Test
  void addToTop_rejectsNullCard() {
    assertThrows(NullPointerException.class, () -> new ZoneState("z").addToTop(null));
  }

  @Test
  void addAll_rejectsNullCollection() {
    assertThrows(NullPointerException.class, () -> new ZoneState("z").addAll(null));
  }

  @Test
  void get_invalidIndex_throws() {
    ZoneState z = new ZoneState("z");
    z.addToTop(new CardInstance("a", "t", true));
    assertThrows(IndexOutOfBoundsException.class, () -> z.get(-1));
    assertThrows(IndexOutOfBoundsException.class, () -> z.get(1));
  }

  @Test
  void shuffle_rejectsNullRandom() {
    ZoneState z = new ZoneState("z");
    z.addToTop(new CardInstance("a", "t", true));
    assertThrows(NullPointerException.class, () -> z.shuffle(null));
  }

  @Test
  void cardsView_isUnmodifiable() {
    ZoneState z = new ZoneState("z");
    CardInstance c = new CardInstance("a", "t", true);
    z.addToTop(c);
    assertThrows(UnsupportedOperationException.class, () -> z.cards().remove(c));
  }

  @Test
  void toString_includesZoneId() {
    ZoneState z = new ZoneState("river");
    assertTrue(z.toString().contains("river"));
  }
}
