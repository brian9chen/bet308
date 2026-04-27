package oogasalad.model.rules.cards;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import oogasalad.model.data.Card;
import org.junit.jupiter.api.Test;

/**
 * @author Lydia Jung
 */
class StandardPlayingCardsTest {

  @Test
  void singleDeckOrdered_returns52CardsWithUniqueIds() {
    List<Card> deck = StandardPlayingCards.singleDeckOrdered();
    assertEquals(52, deck.size());
    Set<String> ids = new HashSet<>();
    for (Card c : deck) {
      assertTrue(ids.add(c.getId()), "duplicate id " + c.getId());
    }
  }

  @Test
  void singleDeckOrdered_firstCard_matchesStandardOrdering() {
    Card first = StandardPlayingCards.singleDeckOrdered().getFirst();
    assertEquals("2_of_Hearts", first.getId());
    assertEquals("Hearts", first.getSuit());
    assertEquals("2", first.getRank());
  }
}
