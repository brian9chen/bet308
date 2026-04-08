package oogasalad.model.rules.composable;

import oogasalad.model.rules.GameAction;
import oogasalad.model.rules.GameTable;
import oogasalad.model.rules.ValidationResult;

/**
 * Betting component for non-betting games.
 */
public final class NoBettingComponent implements BettingComponent {

  @Override
  public ValidationResult validateWager(
      GameAction action,
      GameTable state,
      int minAmount,
      int maxAmount,
      boolean includeExistingBetInAvailable) {
    return ValidationResult.invalid("Betting is disabled for this game");
  }

  @Override
  public void applyWager(GameAction action, GameTable state, boolean replaceExistingBet) {
    throw new IllegalStateException("Betting is disabled for this game");
  }
}

