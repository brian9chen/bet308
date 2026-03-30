package oogasalad.model.rules.blackjack;

import java.util.Random;
import oogasalad.model.data.Deck;

/**
 * Reorders the shoe. Authoring may supply deterministic or other shuffles.
 *
 * @author Michael Lei
 */
@FunctionalInterface
public interface ShuffleStrategy {

  /**
   * @param deck deck to shuffle in place
   * @param random entropy source
   */
  void shuffle(Deck deck, Random random);
}
