package oogasalad.model.rules.composable.components;

import oogasalad.model.rules.GameTable;
import oogasalad.model.rules.composable.OutcomeModel;
import oogasalad.model.rules.composable.WinCondition;
import oogasalad.model.rules.composable.outcomes.WinnerOnlyOutcome;

/**
 * Win condition where first empty hand wins.
 */
public final class EmptyHandWinCondition implements WinCondition {

  @Override
  public OutcomeModel evaluate(GameTable state) {
    for (String seat : state.seatOrder()) {
      if (state.playerHand(seat).isEmpty()) {
        return new WinnerOnlyOutcome(seat);
      }
    }
    return new WinnerOnlyOutcome(state.activePlayerId());
  }
}

