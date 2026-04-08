package oogasalad.model.rules.composable.components;

import oogasalad.model.rules.GameTable;
import oogasalad.model.rules.composable.OutcomeModel;
import oogasalad.model.rules.composable.WinCondition;
import oogasalad.model.rules.composable.outcomes.NoOpOutcome;

/**
 * Placeholder win condition that returns an empty outcome.
 */
public final class NoOpWinCondition implements WinCondition {

  @Override
  public OutcomeModel evaluate(GameTable state) {
    return new NoOpOutcome();
  }
}

