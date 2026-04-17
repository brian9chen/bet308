package oogasalad.model.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import org.junit.jupiter.api.Test;

class PileTest {

  private static Card c(String id) {
    return new Card(id, "H", "1", null);
  }

  private static Pile.Entry e(String id, boolean up) {
    return new Pile.Entry(c(id), up);
  }

  @Test
  void newPile_empty() {
    Pile p = new Pile();
    assertTrue(p.isEmpty());
    assertThrows(NoSuchElementException.class, p::peekTop);
    assertThrows(NoSuchElementException.class, p::drawFromTop);
  }

  @Test
  void addToTop_and_bottom_order() {
    Pile p = new Pile();
    p.addToTop(c("a"), true);
    p.addToTop(c("b"), false);
    p.addToBottom(c("bottom"), true);
    assertEquals("bottom", p.getCard(0).getId());
    assertEquals("a", p.getCard(1).getId());
    assertEquals("b", p.getCard(2).getId());
    assertFalse(p.isFaceUp(2));
  }

  @Test
  void peekTop_peekBottom_drawFromTop_drawFromBottom() {
    Pile p = new Pile();
    p.addToTop(c("x"), true);
    p.addToTop(c("y"), true);
    assertEquals("x", p.peekBottom().card().getId());
    assertEquals("y", p.peekTop().card().getId());
    assertEquals("y", p.drawFromTop().card().getId());
    assertEquals("x", p.drawFromBottom().card().getId());
    assertTrue(p.isEmpty());
  }

  @Test
  void addAllToTop_preservesBlockOrder() {
    Pile p = new Pile();
    p.addAllToTop(List.of(e("a", true), e("b", false)));
    assertEquals("a", p.getCard(0).getId());
    assertEquals("b", p.getCard(1).getId());
    assertTrue(p.isFaceUp(0));
    assertFalse(p.isFaceUp(1));
  }

  @Test
  void addAllToBottom_prependsInIterationOrder() {
    Pile p = new Pile();
    p.addToTop(c("mid"), true);
    p.addAllToBottom(List.of(e("bot", true), e("above_bot", false)));
    assertEquals("bot", p.getCard(0).getId());
    assertEquals("above_bot", p.getCard(1).getId());
    assertEquals("mid", p.getCard(2).getId());
  }

  @Test
  void setFaceUp_noOpWhenSame_orientationUnchanged() {
    Pile p = new Pile();
    p.addToTop(c("z"), true);
    Pile.Entry before = p.getEntry(0);
    p.setFaceUp(0, true);
    assertSameEntry(before, p.getEntry(0));
  }

  @Test
  void setFaceUp_togglesStoredSlot() {
    Pile p = new Pile();
    p.addToTop(c("z"), false);
    p.setFaceUp(0, true);
    assertTrue(p.isFaceUp(0));
  }

  @Test
  void flipAt_toggles() {
    Pile p = new Pile();
    p.addToTop(c("z"), true);
    p.flipAt(0);
    assertFalse(p.isFaceUp(0));
    p.flipAt(0);
    assertTrue(p.isFaceUp(0));
  }

  @Test
  void removeFirstMatching_removesFirstByCardEquals() {
    Pile p = new Pile();
    p.addToTop(c("a"), true);
    p.addToTop(new Card("b", "S", "2", null), true);
    p.addToTop(c("b"), true);
    assertTrue(p.removeFirstMatching(new Card("b", "X", "Y", null)));
    assertEquals(2, p.size());
    assertEquals("a", p.getCard(0).getId());
    assertEquals("b", p.getCard(1).getId());
  }

  @Test
  void removeAt_and_containsCard() {
    Pile p = new Pile();
    p.addToTop(c("a"), true);
    p.addToTop(c("b"), true);
    assertTrue(p.containsCard(c("b")));
    assertEquals("a", p.removeAt(0).card().getId());
    assertFalse(p.containsCard(c("a")));
    assertEquals(1, p.size());
  }

  @Test
  void clear_empties() {
    Pile p = new Pile(List.of(e("a", true)));
    p.clear();
    assertTrue(p.isEmpty());
  }

  @Test
  void entry_flipped() {
    Pile.Entry up = e("k", true);
    Pile.Entry down = up.flipped();
    assertFalse(down.faceUp());
    assertEquals(up.card(), down.card());
  }

  @Test
  void iterator_bottomToTop() {
    Pile p = new Pile();
    p.addToTop(c("a"), true);
    p.addToTop(c("b"), false);
    var it = p.iterator();
    assertEquals("a", it.next().card().getId());
    Pile.Entry second = it.next();
    assertEquals("b", second.card().getId());
    assertFalse(second.faceUp());
    assertFalse(it.hasNext());
  }

  @Test
  void asUnmodifiableList_rejectAdd() {
    Pile p = new Pile(List.of(e("a", true)));
    assertThrows(
        UnsupportedOperationException.class, () -> p.asUnmodifiableList().add(e("b", true)));
  }

  @Test
  void addToTop_nullCardThrows() {
    assertThrows(NullPointerException.class, () -> new Pile().addToTop(null, true));
  }

  @Test
  void constructor_nullThrows() {
    assertThrows(NullPointerException.class, () -> new Pile(null));
  }

  @Test
  void addAllToTop_nullEntryThrows() {
    List<Pile.Entry> bad = new ArrayList<>();
    bad.add(e("ok", true));
    bad.add(null);
    assertThrows(NullPointerException.class, () -> new Pile().addAllToTop(bad));
  }

  @Test
  void containsCard_nullThrows() {
    assertThrows(NullPointerException.class, () -> new Pile().containsCard(null));
  }

  @Test
  void recordEntry_rejectsNullCard() {
    assertThrows(NullPointerException.class, () -> new Pile.Entry(null, true));
  }

  private static void assertSameEntry(Pile.Entry a, Pile.Entry b) {
    assertEquals(a.card().getId(), b.card().getId());
    assertEquals(a.faceUp(), b.faceUp());
  }
}
