package oogasalad.model.rules.blackjack;

import oogasalad.model.data.Deck;

/**
 * Builds the shoe before shuffling. Authoring supplies composition.
 *
 * @author Michael Lei
 */
@FunctionalInterface
public interface DeckFactory {

  /**
   * @return new deck instance
   */
  Deck createDeck();
}
