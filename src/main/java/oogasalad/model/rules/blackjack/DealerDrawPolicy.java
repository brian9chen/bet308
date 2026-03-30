package oogasalad.model.rules.blackjack;

import oogasalad.model.data.Hand;

/**
 * When the dealer must draw another card. Authoring supplies the implementation.
 *
 * @author Michael Lei
 */
@FunctionalInterface
public interface DealerDrawPolicy {

  /**
   * @param dealerHand dealer hand
   * @param evaluator hand evaluator
   * @return true if dealer draws
   */
  boolean shouldHit(Hand dealerHand, BlackjackHandEvaluator evaluator);
}
