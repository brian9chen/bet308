package oogasalad.model.rules.composable.components;

import oogasalad.model.rules.GameTable;
import oogasalad.model.rules.composable.OutcomeModel;
import oogasalad.model.rules.composable.SettlementPolicy;

/**
 * Placeholder settlement policy that performs no state changes.
 */
public final class NoOpSettlementPolicy implements SettlementPolicy {

  @Override
  public void settle(GameTable state, OutcomeModel outcome) {
    // no-op
  }
}

