package oogasalad.model.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import oogasalad.model.rules.cards.StandardPlayingCards;
import org.junit.jupiter.api.Test;

class HandTest {

  private static Card id(String id) {
    return new Card(id, "Hearts", "2", null);
  }

  @Test
  void newHand_isEmpty() {
    Hand h = new Hand();
    assertTrue(h.isEmpty());
    assertEquals(0, h.size());
  }

  @Test
  void constructor_copiesCollection() {
    List<Card> src = List.of(id("a"), id("b"));
    Hand h = new Hand(src);
    assertEquals(2, h.size());
  }

  @Test
  void constructor_defensiveCopy_sourceClearUnchanged() {
    List<Card> src = new ArrayList<>(List.of(id("a")));
    Hand h = new Hand(src);
    src.clear();
    assertEquals(1, h.size());
  }

  @Test
  void addCard_appends() {
    Hand h = new Hand();
    Card c = id("x");
    h.addCard(c);
    assertSameCard(c, h.getCard(0));
    assertEquals(1, h.size());
  }

  @Test
  void addCardAt_inserts() {
    Hand h = new Hand();
    h.addCard(id("a"));
    h.addCard(id("c"));
    h.addCard(1, id("b"));
    assertEquals(List.of(id("a"), id("b"), id("c")), h.asUnmodifiableList());
  }

  @Test
  void addAll_appendsInOrder() {
    Hand h = new Hand();
    h.addAll(List.of(id("a"), id("b")));
    assertEquals(2, h.size());
    assertEquals(id("a"), h.getCard(0));
    assertEquals(id("b"), h.getCard(1));
  }

  @Test
  void removeCardAt_shiftsIndices() {
    Hand h = new Hand(List.of(id("a"), id("b"), id("c")));
    assertEquals(id("b"), h.removeCardAt(1));
    assertEquals(List.of(id("a"), id("c")), h.asUnmodifiableList());
  }

  @Test
  void removeCard_usesEqualsFirstOccurrence() {
    Card shared = id("same");
    Hand h = new Hand(List.of(id("other"), shared));
    assertTrue(h.removeCard(new Card("same", "Spades", "K", null)));
    assertEquals(1, h.size());
    assertEquals(id("other"), h.getCard(0));
  }

  @Test
  void contains_and_indexOf() {
    Card a = id("a");
    Hand h = new Hand(List.of(a, id("b")));
    assertTrue(h.contains(a));
    assertEquals(0, h.indexOf(a));
    assertEquals(-1, h.indexOf(id("z")));
  }

  @Test
  void clear_empties() {
    Hand h = new Hand(List.of(id("x")));
    h.clear();
    assertTrue(h.isEmpty());
  }

  @Test
  void iterator_order() {
    Hand h = new Hand(List.of(id("a"), id("b")));
    var it = h.iterator();
    assertEquals(id("a"), it.next());
    assertEquals(id("b"), it.next());
    assertFalse(it.hasNext());
  }

  @Test
  void asUnmodifiableList_rejectAdd() {
    Hand h = new Hand(List.of(id("x")));
    assertThrows(UnsupportedOperationException.class, () -> h.asUnmodifiableList().add(id("y")));
  }

  @Test
  void addCard_nullThrows() {
    assertThrows(NullPointerException.class, () -> new Hand().addCard(null));
  }

  @Test
  void constructor_nullThrows() {
    assertThrows(NullPointerException.class, () -> new Hand(null));
  }

  @Test
  void addAll_nullElementThrows() {
    List<Card> bad = new ArrayList<>();
    bad.add(id("ok"));
    bad.add(null);
    assertThrows(NullPointerException.class, () -> new Hand().addAll(bad));
  }

  @Test
  void removeCard_nullThrows() {
    assertThrows(NullPointerException.class, () -> new Hand().removeCard(null));
  }

  @Test
  void contains_nullThrows() {
    assertThrows(NullPointerException.class, () -> new Hand().contains(null));
  }

  @Test
  void fanOrder_matchesStandardDeckSlice() {
    List<Card> slice = StandardPlayingCards.singleDeckOrdered().subList(0, 3);
    Hand h = new Hand(slice);
    assertEquals(slice.get(0).getId(), h.getCard(0).getId());
    assertEquals(slice.get(2).getId(), h.getCard(2).getId());
  }

  private static void assertSameCard(Card expected, Card actual) {
    assertEquals(expected.getId(), actual.getId());
  }
}
