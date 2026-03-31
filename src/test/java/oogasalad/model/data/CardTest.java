package oogasalad.model.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Tests the Card class.
 * 
 * @author Brian Chen
 */
class CardTest {

  @Test
  void getters_reflectConstructorArgs() {
    Card c = new Card("2_of_clubs", "Clubs", "2", null);
    assertEquals("2_of_clubs", c.getId());
    assertEquals("Clubs", c.getSuit());
    assertEquals("2", c.getRank());
  }

  @Test
  void nullAttributes_yieldsEmptyAttributeMap() {
    Card c = new Card("id", "S", "R", null);
    assertNull(c.getAttribute("any"));
    assertFalse(c.hasAttribute("any"));
  }

  @Test
  void attributes_defensiveCopy_originalMapMutationDoesNotAffectCard() {
    Map<String, Object> live = new HashMap<>();
    live.put("power", 7);
    Card c = new Card("c1", "Wild", "Draw", live);
    live.put("power", 99);
    live.put("extra", true);
    assertEquals(7, c.getAttribute("power"));
    assertFalse(c.hasAttribute("extra"));
  }

  @Test
  void getAttribute_and_hasAttribute() {
    Map<String, Object> attrs = new HashMap<>();
    attrs.put("label", "bonus");
    attrs.put("count", 3);
    Card c = new Card("uno_red_5", "Red", "5", attrs);
    assertEquals("bonus", c.getAttribute("label"));
    assertEquals(3, c.getAttribute("count"));
    assertTrue(c.hasAttribute("label"));
    assertFalse(c.hasAttribute("missing"));
  }

  @Test
  void matches_bothNullCriteria_alwaysTrue() {
    Card c = new Card("x", "Hearts", "Ace", null);
    assertTrue(c.matches(null, null));
  }

  @Test
  void matches_nullSuit_ignoresSuit() {
    Card c = new Card("x", "Diamonds", "10", null);
    assertTrue(c.matches(null, "10"));
    assertFalse(c.matches(null, "Jack"));
  }

  @Test
  void matches_nullRank_ignoresRank() {
    Card c = new Card("x", "Spades", "King", null);
    assertTrue(c.matches("Spades", null));
    assertFalse(c.matches("Hearts", null));
  }

  @Test
  void matches_bothSpecified_requiresBoth() {
    Card c = new Card("x", "Clubs", "4", null);
    assertTrue(c.matches("Clubs", "4"));
    assertFalse(c.matches("Hearts", "4"));
    assertFalse(c.matches("Clubs", "5"));
  }

  @Test
  void equals_and_hashCode_useIdOnly() {
    Card a = new Card("same_id", "Hearts", "Ace", null);
    Card b = new Card("same_id", "Spades", "King", Map.of("k", 1));
    assertEquals(a, b);
    assertEquals(a.hashCode(), b.hashCode());
  }

  @Test
  void equals_differentId_notEqualEvenWhenSuitAndRankMatch() {
    Card a = new Card("a", "Hearts", "Ace", null);
    Card b = new Card("b", "Hearts", "Ace", null);
    assertNotEquals(a, b);
  }

  @Test
  void equals_reflexive_notEqualToNullOrWrongType() {
    Card c = new Card("id", "S", "R", null);
    assertEquals(c, c);
    assertNotEquals(null, c);
    assertNotEquals("id", c);
  }

  @Test
  void toString_usesRankAndSuit() {
    Card c = new Card("x", "Hearts", "Queen", null);
    assertEquals("Queen of Hearts", c.toString());
  }
}
