package oogasalad.model.rules.cards;

import java.util.ArrayList;
import java.util.List;
import oogasalad.model.constants.GameDefaults;
import oogasalad.model.data.Card;

/**
 * Builds standard suited decks for shared card stock.
 *
 * @author Michael Lei
 */
public final class StandardPlayingCards {

  private static final String[] SUITS = {"Hearts", "Diamonds", "Clubs", "Spades"};
  private static final String[] RANKS = {
    "2", "3", "4", "5", "6", "7", "8", "9", "10", "Jack", "Queen", "King", "Ace"
  };

  private StandardPlayingCards() {}

  /**
   * One 52 card deck; bottom to top order matches iteration order like a stacked deck.
   *
   * @return ordered cards
   */
  public static List<Card> singleDeckOrdered() {
    List<Card> out = new ArrayList<>(GameDefaults.STANDARD_DECK_SIZE);
    for (String suit : SUITS) {
      for (String rank : RANKS) {
        String id = rank + "_of_" + suit;
        out.add(new Card(id, suit, rank));
      }
    }
    return out;
  }
}
