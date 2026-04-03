package oogasalad.model.rules.blackjack;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import oogasalad.model.data.Card;
import oogasalad.model.data.Hand;
import oogasalad.model.rules.cards.StandardPlayingCards;
import oogasalad.model.table.RulesTableState;
import org.junit.jupiter.api.Test;

/**
 * Tests for blackjack rules helpers.
 *
 * @author Michael Lei
 * @author Brian Chen
 */
class BlackjackRulesTest {

  private static final BlackjackRules RULES = BlackjackRuleFactory.createDefault();

  /** Index of {@code rank} within one suit in {@link StandardPlayingCards#singleDeckOrdered()}. */
  private static int rankIndexInSuit(String rank) {
    String[] ranks = {
      "2", "3", "4", "5", "6", "7", "8", "9", "10", "Jack", "Queen", "King", "Ace"
    };
    for (int i = 0; i < ranks.length; i++) {
      if (ranks[i].equals(rank)) {
        return i;
      }
    }
    throw new IllegalArgumentException(rank);
  }

  private static Card cardFromStandardDeck(int suitIndex, String rank) {
    List<Card> deck = StandardPlayingCards.singleDeckOrdered();
    return deck.get(suitIndex * 13 + rankIndexInSuit(rank));
  }

  @Test
  void allPlayersBust_trueWhenEverySeatOver21() {
    RulesTableState table = new RulesTableState(List.of("a", "b"), 1000);
    Hand ha = table.playerHand("a");
    ha.addCard(cardFromStandardDeck(0, "10"));
    ha.addCard(cardFromStandardDeck(1, "10"));
    ha.addCard(cardFromStandardDeck(2, "10"));
    Hand hb = table.playerHand("b");
    hb.addCard(cardFromStandardDeck(3, "King"));
    hb.addCard(cardFromStandardDeck(0, "Queen"));
    hb.addCard(cardFromStandardDeck(1, "5"));
    assertTrue(RULES.allPlayersBust(table));
  }

  @Test
  void allPlayersBust_falseWhenAnyPlayerNotBust() {
    RulesTableState table = new RulesTableState(List.of("a", "b"), 1000);
    Hand ha = table.playerHand("a");
    ha.addCard(cardFromStandardDeck(0, "10"));
    ha.addCard(cardFromStandardDeck(1, "9"));
    Hand hb = table.playerHand("b");
    hb.addCard(cardFromStandardDeck(2, "10"));
    hb.addCard(cardFromStandardDeck(3, "10"));
    hb.addCard(cardFromStandardDeck(0, "10"));
    assertFalse(RULES.allPlayersBust(table));
  }
}
