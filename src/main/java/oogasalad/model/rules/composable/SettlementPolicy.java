package oogasalad.model.rules.composable;

import oogasalad.model.rules.GameTable;

/**
 * Applies balances/results updates for a resolved outcome.
 *
 * @author Allen Yao
 */
public interface SettlementPolicy {

  void settle(GameTable state, OutcomeModel outcome);
}
