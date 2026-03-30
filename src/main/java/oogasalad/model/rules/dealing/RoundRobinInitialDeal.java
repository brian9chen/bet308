package oogasalad.model.rules.dealing;

import oogasalad.model.rules.GameTable;

/**
 * Deals fullTablePasses rounds: each round gives one card to each player in order then one to the
 * dealer. Two rounds matches common casino blackjack.
 *
 * @param fullTablePasses number of full table passes
 * @author Michael Lei
 */
public record RoundRobinInitialDeal(int fullTablePasses) implements InitialDealStrategy {

  public RoundRobinInitialDeal {
    if (fullTablePasses < 1) {
      throw new IllegalArgumentException("fullTablePasses");
    }
  }

  @Override
  public int cardsRequiredForInitialDeal(int seatedPlayerCount) {
    return fullTablePasses * (seatedPlayerCount + 1);
  }

  @Override
  public void dealInitialHands(GameTable state) {
    for (int p = 0; p < fullTablePasses; p++) {
      for (String seat : state.seatOrder()) {
        state.drawToHand(state.playerHand(seat));
      }
      state.drawToHand(state.dealerHand());
    }
  }
}
