package oogasalad.model.rules.composable.components;

import oogasalad.model.rules.GameTable;
import oogasalad.model.rules.RoundResult;
import oogasalad.model.rules.composable.OutcomeModel;
import oogasalad.model.rules.composable.SettlementPolicy;
import oogasalad.model.rules.composable.outcomes.WinnerOnlyOutcome;

/**
 * Settlement policy marking winner as WIN and others as LOSE without chip transfer.
 */
public final class ZeroSumWinnerSettlementPolicy implements SettlementPolicy {

  @Override
  public void settle(GameTable state, OutcomeModel outcome) {
    if (!(outcome instanceof WinnerOnlyOutcome winnerOutcome)) {
      throw new IllegalArgumentException("Expected WinnerOnlyOutcome");
    }
    state.clearRoundResults();
    for (String seat : state.seatOrder()) {
      state.setRoundResult(
          seat, new RoundResult(seat.equals(winnerOutcome.winnerId()) ? RoundResult.WIN : RoundResult.LOSE, 0));
      state.setBet(seat, 0);
    }
  }
}

