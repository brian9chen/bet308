package oogasalad.model.rules.dealing;

import oogasalad.model.rules.GameTable;

/**
 * How many cards the initial deal needs and how they are dealt to seats and dealer.
 *
 * @author Michael Lei
 */
public interface InitialDealStrategy {

  /**
   * Minimum cards that must remain in the shoe for this deal.
   *
   * @param seatedPlayerCount number of non dealer seats
   * @return cards required
   */
  int cardsRequiredForInitialDeal(int seatedPlayerCount);

  /**
   * @param state table state to deal into
   */
  void dealInitialHands(GameTable state);
}
