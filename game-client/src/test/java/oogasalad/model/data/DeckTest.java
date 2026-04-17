package oogasalad.model.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Random;
import oogasalad.model.rules.cards.StandardPlayingCards;
import org.junit.jupiter.api.Test;

class DeckTest {

  private static Card id(String id) {
    return new Card(id, "Hearts", "2", null);
  }

  @Test
  void newDeck_isEmpty() {
    Deck d = new Deck();
    assertTrue(d.isEmpty());
    assertEquals(0, d.size());
    assertThrows(NoSuchElementException.class, d::peekTop);
    assertThrows(NoSuchElementException.class, d::drawFromTop);
  }

  @Test
  void constructor_defensiveCopy_sourceMutationIgnored() {
    List<Card> src = new ArrayList<>(List.of(id("a"), id("b")));
    Deck d = new Deck(src);
    src.clear();
    assertEquals(2, d.size());
  }

  @Test
  void addToTop_then_drawFromTop_order() {
    Deck d = new Deck();
    Card first = id("bottom");
    Card second = id("top");
    d.addToTop(first);
    d.addToTop(second);
    assertSame(second, d.peekTop());
    assertSame(second, d.drawFromTop());
    assertSame(first, d.drawFromTop());
    assertTrue(d.isEmpty());
  }

  @Test
  void addToBottom_insertsUnderExistingStack() {
    Deck d = new Deck();
    d.addToTop(id("old_top"));
    d.addToBottom(id("new_bottom"));
    assertEquals(id("new_bottom"), d.asUnmodifiableList().getFirst());
    assertEquals(id("old_top"), d.asUnmodifiableList().getLast());
  }

  @Test
  void addAllToTop_order() {
    Deck d = new Deck();
    d.addAllToTop(List.of(id("a"), id("b")));
    assertEquals(id("b"), d.drawFromTop());
    assertEquals(id("a"), d.drawFromTop());
  }

  @Test
  void addAllToBottom_prependsBlock() {
    Deck d = new Deck();
    d.addToTop(id("mid"));
    d.addAllToBottom(List.of(id("bottom"), id("above_bottom")));
    List<Card> list = d.asUnmodifiableList();
    assertEquals(List.of(id("bottom"), id("above_bottom"), id("mid")), list);
  }

  @Test
  void shuffle_withFixedSeed_isDeterministic() {
    List<Card> cards = StandardPlayingCards.singleDeckOrdered().subList(0, 10);
    Deck a = new Deck(cards);
    Deck b = new Deck(cards);
    a.shuffle(new Random(42));
    b.shuffle(new Random(42));
    assertEquals(a.asUnmodifiableList(), b.asUnmodifiableList());
  }

  @Test
  void clear_removesAll() {
    Deck d = new Deck(List.of(id("x")));
    d.clear();
    assertTrue(d.isEmpty());
  }

  @Test
  void iterator_bottomToTop() {
    Deck d = new Deck();
    d.addToTop(id("a"));
    d.addToTop(id("b"));
    var it = d.iterator();
    assertEquals(id("a"), it.next());
    assertEquals(id("b"), it.next());
    assertFalse(it.hasNext());
  }

  @Test
  void asUnmodifiableList_reflectsLiveDeck() {
    Deck d = new Deck();
    d.addToTop(id("only"));
    assertEquals(1, d.asUnmodifiableList().size());
    d.drawFromTop();
    assertTrue(d.asUnmodifiableList().isEmpty());
  }

  @Test
  void asUnmodifiableList_rejectStructuralChange() {
    Deck d = new Deck(List.of(id("x")));
    assertThrows(UnsupportedOperationException.class, () -> d.asUnmodifiableList().add(id("y")));
  }

  @Test
  void addToTop_nullThrows() {
    assertThrows(NullPointerException.class, () -> new Deck().addToTop(null));
  }

  @Test
  void shuffle_nullRandomThrows() {
    assertThrows(NullPointerException.class, () -> new Deck().shuffle(null));
  }

  @Test
  void constructor_nullCollectionThrows() {
    assertThrows(NullPointerException.class, () -> new Deck(null));
  }

  @Test
  void addAllToTop_nullElementThrows() {
    List<Card> bad = new ArrayList<>();
    bad.add(id("ok"));
    bad.add(null);
    assertThrows(NullPointerException.class, () -> new Deck().addAllToTop(bad));
  }

  @Test
  void peekTop_repeatedPeek_sameReference() {
    Deck d = new Deck(List.of(id("sole")));
    assertSame(d.peekTop(), d.peekTop());
  }
}
