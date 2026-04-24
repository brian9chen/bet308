package oogasalad.model.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import org.junit.jupiter.api.Test;

/**
 * Tests the Card class.
 *
 * @author Brian Chen
 */
class CardTest {

  @Test
  void getters_reflectConstructorArgs() {
    Card c = new Card("2_of_clubs", "Clubs", "2");
    assertEquals("2_of_clubs", c.getId());
    assertEquals("Clubs", c.getSuit());
    assertEquals("2", c.getRank());
  }

  @Test
  void equals_and_hashCode_useIdOnly() {
    Card a = new Card("same_id", "Hearts", "Ace");
    Card b = new Card("same_id", "Spades", "King");
    assertEquals(a, b);
    assertEquals(a.hashCode(), b.hashCode());
  }

  @Test
  void equals_differentId_notEqualEvenWhenSuitAndRankMatch() {
    Card a = new Card("a", "Hearts", "Ace");
    Card b = new Card("b", "Hearts", "Ace");
    assertNotEquals(a, b);
  }

  @Test
  void equals_reflexive_notEqualToNullOrWrongType() {
    Card c = new Card("id", "S", "R");
    assertEquals(c, c);
    assertNotEquals(null, c);
    assertNotEquals("id", c);
  }

  @Test
  void toString_usesRankAndSuit() {
    Card c = new Card("x", "Hearts", "Queen");
    assertEquals("Queen of Hearts", c.toString());
  }
}
